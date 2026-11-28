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

/** Durable, conservative accounting of estimated units for one Google project. */
public final class DailyQuotaBudget {
    private static final ZoneId PACIFIC = ZoneId.of("America/Los_Angeles");
    private final int dailyLimit;
    private final Path stateFile;
    private final Clock clock;

    public DailyQuotaBudget(int dailyLimit, Path stateFile, Clock clock) {
        if (dailyLimit < 1) throw new IllegalArgumentException("dailyLimit must be positive");
        this.dailyLimit = dailyLimit;
        this.stateFile = stateFile.toAbsolutePath().normalize();
        this.clock = clock;
    }

    /** Reserve the complete upper bound before any YouTube call; unused units are not refunded. */
    public synchronized Reservation reserve(int units) {
        if (units < 1) throw new IllegalArgumentException("units must be positive");
        var day = today();
        try {
            Files.createDirectories(stateFile.getParent());
            var lockFile = stateFile.resolveSibling(stateFile.getFileName() + ".lock");
            try (var channel = FileChannel.open(lockFile, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
                 var lock = channel.lock()) {
                int used = 0;
                if (Files.exists(stateFile)) {
                    var state = new Properties();
                    try (var input = Files.newInputStream(stateFile)) { state.load(input); }
                    var savedDay = LocalDate.parse(state.getProperty("day"));
                    int savedUsed = Integer.parseInt(state.getProperty("reserved"));
                    if (savedUsed < 0 || savedDay.isAfter(day)) throw new IOException("Invalid quota state");
                    if (savedDay.equals(day)) used = savedUsed;
                }
                if (units > dailyLimit - used) {
                    throw new RecommendationException(RecommendationException.Code.QUOTA_EXCEEDED);
                }
                var state = new Properties();
                state.setProperty("day", day.toString());
                state.setProperty("reserved", Integer.toString(used + units));
                var temporary = Files.createTempFile(stateFile.getParent(), "quota-", ".tmp");
                try {
                    try (var output = Files.newOutputStream(temporary)) { state.store(output, "Estimated YouTube units only"); }
                    try {
                        Files.move(temporary, stateFile, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                    } catch (java.nio.file.AtomicMoveNotSupportedException unsupported) {
                        Files.move(temporary, stateFile, StandardCopyOption.REPLACE_EXISTING);
                    }
                } finally {
                    Files.deleteIfExists(temporary);
                }
                return new Reservation(day, units);
            }
        } catch (RecommendationException failure) {
            throw failure;
        } catch (Exception failure) {
            throw new RecommendationException(RecommendationException.Code.QUOTA_STATE_UNAVAILABLE);
        }
    }

    private LocalDate today() { return LocalDate.now(clock.withZone(PACIFIC)); }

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
}
