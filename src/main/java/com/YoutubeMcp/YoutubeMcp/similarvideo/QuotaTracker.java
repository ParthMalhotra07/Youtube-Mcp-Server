package com.YoutubeMcp.YoutubeMcp.similarvideo;

import com.YoutubeMcp.YoutubeMcp.recommendation.DailyQuotaBudget;
import com.YoutubeMcp.YoutubeMcp.recommendation.RecommendationException;
import java.time.Clock;
import java.util.Objects;

/**
 * Local daily quota budget backed by the shared {@link DailyQuotaBudget} ledger so discovery
 * (similar videos and similar channels) and OAuth-backed workflows share one accounting source
 * per Google Cloud project (NFR-03, TQ-6).
 *
 * <p>Supports bounded workflow reservations via {@link #beginWorkflow(int)}: the estimated cost is
 * held upfront before the first API call, provider calls draw from that hold without
 * double-counting, retries reaching YouTube are charged per attempt, and cache hits release
 * unused hold units on completion.
 */
public final class QuotaTracker {

    private final DailyQuotaBudget budget;
    private final ThreadLocal<WorkflowScope> activeScope = new ThreadLocal<>();

    public QuotaTracker(DailyQuotaBudget budget) {
        this.budget = Objects.requireNonNull(budget, "budget");
    }

    public QuotaTracker(int dailyBudget, Clock clock) {
        if (dailyBudget <= 0) {
            throw new IllegalArgumentException("Daily quota budget must be positive");
        }
        this.budget = new DailyQuotaBudget(dailyBudget, Objects.requireNonNull(clock, "clock"));
    }

    /**
     * Reserves the estimated upper bound of a bounded workflow before its first YouTube call.
     * Provider calls on this thread draw from the reservation rather than double-counting.
     */
    public WorkflowScope beginWorkflow(int estimatedUnits) {
        requirePositive(estimatedUnits);
        try {
            DailyQuotaBudget.WorkflowReservation reservation = budget.reserveWorkflow(estimatedUnits);
            WorkflowScope previous = activeScope.get();
            WorkflowScope scope = new WorkflowScope(reservation, previous);
            activeScope.set(scope);
            return scope;
        } catch (RecommendationException failure) {
            if (failure.code() == RecommendationException.Code.QUOTA_EXCEEDED) {
                throw new QuotaBudgetExceededException(estimatedUnits, budget.remaining());
            }
            throw failure;
        }
    }

    /** Rejects the work if the budget cannot cover it. Does not use any quota. */
    public void ensureAvailable(int units) {
        requirePositive(units);
        int available = budget.remaining() + currentHoldRemaining();
        if (units > available) {
            throw new QuotaBudgetExceededException(units, available);
        }
    }

    /**
     * Records the quota a call is about to use, or rejects it if the budget cannot cover it.
     * When running inside {@link #beginWorkflow(int)}, draws from the active workflow hold first
     * to prevent double-counting across reservation and provider layers.
     */
    public void charge(int units) {
        requirePositive(units);
        WorkflowScope scope = activeScope.get();
        try {
            if (scope != null) {
                scope.reservation.consume(units);
            } else {
                budget.charge(units);
            }
        } catch (RecommendationException failure) {
            if (failure.code() == RecommendationException.Code.QUOTA_EXCEEDED) {
                throw new QuotaBudgetExceededException(units, budget.remaining());
            }
            throw failure;
        }
    }

    public int remaining() {
        return budget.remaining();
    }

    /** Returns the configured daily budget. */
    public int dailyBudget() {
        return budget.dailyLimit();
    }

    /** Returns the locally estimated committed API units used today. */
    public int usedToday() {
        return budget.usedToday();
    }

    /** Returns the units currently held by active in-flight workflow reservations. */
    public int activeReservations() {
        return budget.activeReservations();
    }

    private int currentHoldRemaining() {
        WorkflowScope scope = activeScope.get();
        return scope == null ? 0 : scope.reservation.holdRemaining();
    }

    private static void requirePositive(int units) {
        if (units <= 0) {
            throw new IllegalArgumentException("Quota units must be positive");
        }
    }

    public final class WorkflowScope implements AutoCloseable {
        private final DailyQuotaBudget.WorkflowReservation reservation;
        private final WorkflowScope previous;
        private boolean closed;

        private WorkflowScope(DailyQuotaBudget.WorkflowReservation reservation, WorkflowScope previous) {
            this.reservation = reservation;
            this.previous = previous;
        }

        @Override
        public void close() {
            if (!closed) {
                closed = true;
                try {
                    reservation.close();
                } finally {
                    if (previous != null) {
                        activeScope.set(previous);
                    } else {
                        activeScope.remove();
                    }
                }
            }
        }
    }
}
