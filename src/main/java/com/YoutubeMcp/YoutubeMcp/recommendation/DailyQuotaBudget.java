package com.YoutubeMcp.YoutubeMcp.recommendation;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Properties;

/**
 * Shared, conservative daily accounting of estimated YouTube Data API v3 units for one Google
 * Cloud project (SRS NFR-03, TQ-6).
 *
 * <p>Supports two complementary mechanisms on one shared balance:
 * <ul>
 *   <li>{@link #reserveWorkflow(int)} holds an estimated upper bound before a workflow's first API
 *       call, settles each actual call (including retries) as it reaches YouTube without
 *       double-counting, and releases unused holds on close (so cache hits cost nothing).</li>
 *   <li>{@link #reserve(int)} commits a fixed upfront reservation immediately to the ledger,
 *       retained for direct reservation callers and tests.</li>
 * </ul>
 *
 * <p>When {@code stateFile} is non-null, committed usage is persisted atomically with a file lock
 * and resets at midnight Pacific Time ({@code America/Los_Angeles}). When {@code stateFile} is
 * {@code null}, accounting stays in process memory.
 */
public final class DailyQuotaBudget {
    private static final ZoneId PACIFIC = ZoneId.of("America/Los_Angeles");
    private final int dailyLimit;
    private final Path stateFile;
    private final Clock clock;

    private LocalDate inMemoryDay;
    private int inMemoryUsed;
    private int activeReservations;

    public DailyQuotaBudget(int dailyLimit, Path stateFile, Clock clock) {
        if (dailyLimit < 1) throw new IllegalArgumentException("dailyLimit must be positive");
        this.dailyLimit = dailyLimit;
        this.stateFile = stateFile == null ? null : stateFile.toAbsolutePath().normalize();
        this.clock = clock;
        this.inMemoryDay = today();
    }

    /** In-memory budget for unit tests and non-persisted profiles. */
    public DailyQuotaBudget(int dailyLimit, Clock clock) {
        this(dailyLimit, null, clock);
    }

    public int dailyLimit() {
        return dailyLimit;
    }

    /** Locally estimated committed API units used today (excluding released or unspent holds). */
    public synchronized int usedToday() {
        var day = today();
        return withLedgerLock(day, used -> used);
    }

    /** Units currently held by active, in-flight bounded workflows. */
    public synchronized int activeReservations() {
        return activeReservations;
    }

    /** Remaining local estimate after both committed usage and active in-flight reservations. */
    public synchronized int remaining() {
        var day = today();
        return withLedgerLock(day, used -> Math.max(0, dailyLimit - used - activeReservations));
    }

    /** Checks whether {@code units} fit in the remaining balance without modifying any counters. */
    public synchronized void ensureAvailable(int units) {
        requirePositive(units);
        var day = today();
        withLedgerLock(day, used -> {
            if (units > dailyLimit - used - activeReservations) {
                throw new RecommendationException(RecommendationException.Code.QUOTA_EXCEEDED);
            }
            return null;
        });
    }

    /** Directly commits {@code units} to today's committed usage. */
    public synchronized void charge(int units) {
        requirePositive(units);
        var day = today();
        mutateLedger(day, used -> {
            if (units > dailyLimit - used - activeReservations) {
                throw new RecommendationException(RecommendationException.Code.QUOTA_EXCEEDED);
            }
            return used + units;
        });
    }

    /**
     * Reserves the estimated upper bound for a bounded workflow before its first YouTube call.
     * Actual API calls settle against this hold (no double-counting), retries beyond the hold
     * draw from remaining budget if available, and unused hold units are released on close.
     */
    public synchronized WorkflowReservation reserveWorkflow(int estimatedUnits) {
        requirePositive(estimatedUnits);
        var day = today();
        withLedgerLock(day, used -> {
            if (estimatedUnits > dailyLimit - used - activeReservations) {
                throw new RecommendationException(RecommendationException.Code.QUOTA_EXCEEDED);
            }
            activeReservations += estimatedUnits;
            return null;
        });
        return new WorkflowReservation(day, estimatedUnits);
    }

    /** Reserve the complete upper bound upfront; unused units are not refunded. */
    public synchronized Reservation reserve(int units) {
        requirePositive(units);
        var day = today();
        mutateLedger(day, used -> {
            if (units > dailyLimit - used - activeReservations) {
                throw new RecommendationException(RecommendationException.Code.QUOTA_EXCEEDED);
            }
            return used + units;
        });
        return new Reservation(day, units);
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(PACIFIC));
    }

    private static void requirePositive(int units) {
        if (units < 1) throw new IllegalArgumentException("units must be positive");
    }

    private <T> T withLedgerLock(LocalDate day, LedgerReader<T> reader) {
        if (stateFile == null) {
            if (!day.equals(inMemoryDay)) {
                inMemoryDay = day;
                inMemoryUsed = 0;
            }
            return reader.read(inMemoryUsed);
        }
        try {
            Files.createDirectories(stateFile.getParent());
            var lockFile = stateFile.resolveSibling(stateFile.getFileName() + ".lock");
            try (var channel = FileChannel.open(lockFile, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
                 var lock = channel.lock()) {
                int used = readStateFile(day);
                return reader.read(used);
            }
        } catch (RecommendationException failure) {
            throw failure;
        } catch (Exception failure) {
            throw new RecommendationException(RecommendationException.Code.QUOTA_STATE_UNAVAILABLE);
        }
    }

    private void mutateLedger(LocalDate day, LedgerMutator mutator) {
        if (stateFile == null) {
            if (!day.equals(inMemoryDay)) {
                inMemoryDay = day;
                inMemoryUsed = 0;
            }
            inMemoryUsed = mutator.nextUsed(inMemoryUsed);
            return;
        }
        try {
            Files.createDirectories(stateFile.getParent());
            var lockFile = stateFile.resolveSibling(stateFile.getFileName() + ".lock");
            try (var channel = FileChannel.open(lockFile, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
                 var lock = channel.lock()) {
                int used = readStateFile(day);
                int updated = mutator.nextUsed(used);
                writeStateFile(day, updated);
            }
        } catch (RecommendationException failure) {
            throw failure;
        } catch (Exception failure) {
            throw new RecommendationException(RecommendationException.Code.QUOTA_STATE_UNAVAILABLE);
        }
    }

    private int readStateFile(LocalDate day) throws IOException {
        if (!Files.exists(stateFile)) {
            return 0;
        }
        var state = new Properties();
        try (var input = Files.newInputStream(stateFile)) {
            state.load(input);
        }
        String dayProp = state.getProperty("day");
        String reservedProp = state.getProperty("reserved");
        if (dayProp == null || reservedProp == null) {
            throw new IOException("Invalid quota state");
        }
        var savedDay = LocalDate.parse(dayProp);
        int savedUsed = Integer.parseInt(reservedProp);
        if (savedUsed < 0 || savedDay.isAfter(day)) {
            throw new IOException("Invalid quota state");
        }
        return savedDay.equals(day) ? savedUsed : 0;
    }

    private void writeStateFile(LocalDate day, int updated) throws IOException {
        var state = new Properties();
        state.setProperty("day", day.toString());
        state.setProperty("reserved", Integer.toString(updated));
        var temporary = Files.createTempFile(stateFile.getParent(), "quota-", ".tmp");
        try {
            try (var output = Files.newOutputStream(temporary)) {
                state.store(output, "Estimated YouTube units only");
            }
            try {
                Files.move(temporary, stateFile, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (java.nio.file.AtomicMoveNotSupportedException unsupported) {
                Files.move(temporary, stateFile, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    @FunctionalInterface
    private interface LedgerReader<T> {
        T read(int used);
    }

    @FunctionalInterface
    private interface LedgerMutator {
        int nextUsed(int used);
    }

    public final class Reservation {
        private final LocalDate day;
        private int remaining;

        private Reservation(LocalDate day, int remaining) {
            this.day = day;
            this.remaining = remaining;
        }

        public synchronized void beforeCall() {
            if (!day.equals(today()) || remaining == 0) {
                throw new RecommendationException(RecommendationException.Code.QUOTA_EXCEEDED);
            }
            remaining--;
        }
    }

    /**
     * Scoped workflow reservation that settles actual YouTube calls (including retries) against
     * the pre-reserved hold without double-counting, and releases unused units on close.
     */
    public final class WorkflowReservation implements AutoCloseable {
        private final LocalDate day;
        private int holdRemaining;
        private boolean closed;

        private WorkflowReservation(LocalDate day, int holdRemaining) {
            this.day = day;
            this.holdRemaining = holdRemaining;
        }

        public int holdRemaining() {
            synchronized (DailyQuotaBudget.this) {
                return closed ? 0 : holdRemaining;
            }
        }

        /**
         * Accounts for one real YouTube API call of {@code cost} units before the request is sent.
         * Uses units already held in this reservation first; only excess (such as retries beyond
         * the estimate) requires additional remaining budget.
         */
        public void consume(int cost) {
            requirePositive(cost);
            synchronized (DailyQuotaBudget.this) {
                if (closed) {
                    throw new IllegalStateException("Workflow quota reservation is already closed");
                }
                var currentDay = today();
                if (!day.equals(currentDay)) {
                    throw new RecommendationException(RecommendationException.Code.QUOTA_EXCEEDED);
                }
                int fromHold = Math.min(cost, holdRemaining);
                int extra = cost - fromHold;
                mutateLedger(currentDay, used -> {
                    if (extra > dailyLimit - used - activeReservations) {
                        throw new RecommendationException(RecommendationException.Code.QUOTA_EXCEEDED);
                    }
                    return used + cost;
                });
                holdRemaining -= fromHold;
                activeReservations -= fromHold;
            }
        }

        @Override
        public void close() {
            synchronized (DailyQuotaBudget.this) {
                if (!closed) {
                    activeReservations -= holdRemaining;
                    holdRemaining = 0;
                    closed = true;
                }
            }
        }
    }
}
