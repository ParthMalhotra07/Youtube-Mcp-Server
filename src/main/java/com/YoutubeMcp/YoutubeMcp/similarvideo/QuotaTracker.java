package com.YoutubeMcp.YoutubeMcp.similarvideo;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * Local daily quota budget. It only counts calls made by this server, not other users of the
 * same Google project, so it is a safeguard in front of Google's own limit, not a replacement
 * for it. The day rolls over at midnight Pacific time, when Google resets quota (to confirm).
 */
public final class QuotaTracker {

    static final ZoneId RESET_ZONE = ZoneId.of("America/Los_Angeles");

    private final int dailyBudget;
    private final Clock clock;
    private LocalDate day;
    private int used;

    public QuotaTracker(int dailyBudget, Clock clock) {
        if (dailyBudget <= 0) {
            throw new IllegalArgumentException("Daily quota budget must be positive");
        }
        this.dailyBudget = dailyBudget;
        this.clock = clock;
        this.day = today();
    }

    /** Rejects the work if the budget cannot cover it. Does not use any quota. */
    public synchronized void ensureAvailable(int units) {
        requirePositive(units);
        rollOver();
        if (units > dailyBudget - used) {
            throw new QuotaBudgetExceededException(units, dailyBudget - used);
        }
    }

    /** Records the quota a call is about to use, or rejects it if the budget cannot cover it. */
    public synchronized void charge(int units) {
        ensureAvailable(units);
        used += units;
    }

    public synchronized int remaining() {
        rollOver();
        return dailyBudget - used;
    }

    private void rollOver() {
        LocalDate today = today();
        if (!today.equals(day)) {
            day = today;
            used = 0;
        }
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(RESET_ZONE));
    }

    private static void requirePositive(int units) {
        if (units <= 0) {
            throw new IllegalArgumentException("Quota units must be positive");
        }
    }
}
