package com.YoutubeMcp.YoutubeMcp.similarvideo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class QuotaTrackerTest {

    /** A clock the test can move. */
    private static final class MovableClock extends Clock {
        private Instant now;

        MovableClock(String instant) {
            this.now = Instant.parse(instant);
        }

        void set(String instant) {
            this.now = Instant.parse(instant);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return Clock.fixed(now, zone);
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    @Test
    void startsWithTheFullBudget() {
        assertThat(new QuotaTracker(10_000, Clock.systemUTC()).remaining()).isEqualTo(10_000);
    }

    @Test
    void chargeReducesTheRemainingBudget() {
        QuotaTracker quota = new QuotaTracker(1_000, Clock.systemUTC());

        quota.charge(100);
        quota.charge(1);

        assertThat(quota.remaining()).isEqualTo(899);
    }

    @Test
    void ensureAvailableDoesNotUseAnyQuota() {
        QuotaTracker quota = new QuotaTracker(1_000, Clock.systemUTC());

        quota.ensureAvailable(500);
        quota.ensureAvailable(500);

        assertThat(quota.remaining()).isEqualTo(1_000);
    }

    @Test
    void rejectsWorkThatDoesNotFitAndReportsTheNumbers() {
        QuotaTracker quota = new QuotaTracker(100, Clock.systemUTC());

        assertThatThrownBy(() -> quota.ensureAvailable(101))
                .isInstanceOfSatisfying(QuotaBudgetExceededException.class, e -> {
                    assertThat(e.required()).isEqualTo(101);
                    assertThat(e.remaining()).isEqualTo(100);
                    assertThat(e.errorCode()).isEqualTo(ErrorCode.QUOTA_BUDGET_EXCEEDED);
                });
    }

    @Test
    void exactlyTheRemainingBudgetIsAllowed() {
        QuotaTracker quota = new QuotaTracker(100, Clock.systemUTC());

        quota.charge(100);

        assertThat(quota.remaining()).isZero();
    }

    @Test
    void aRejectedChargeLeavesTheBudgetUntouched() {
        QuotaTracker quota = new QuotaTracker(150, Clock.systemUTC());
        quota.charge(100);

        assertThatThrownBy(() -> quota.charge(100)).isInstanceOf(QuotaBudgetExceededException.class);

        assertThat(quota.remaining()).isEqualTo(50);
    }

    @Test
    void budgetResetsAtMidnightPacificNotUtc() {
        MovableClock clock = new MovableClock("2026-11-24T07:00:00Z"); // 23:00 on 23 Nov in Pacific time
        QuotaTracker quota = new QuotaTracker(200, clock);
        quota.charge(150);

        clock.set("2026-11-24T07:59:00Z"); // 23:59 Pacific, still the same quota day
        assertThat(quota.remaining()).isEqualTo(50);

        clock.set("2026-11-24T08:01:00Z"); // 00:01 Pacific, a new quota day
        assertThat(quota.remaining()).isEqualTo(200);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, -10_000})
    void budgetMustBePositive(int budget) {
        assertThatThrownBy(() -> new QuotaTracker(budget, Clock.systemUTC()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void chargesMustBePositive(int units) {
        QuotaTracker quota = new QuotaTracker(100, Clock.systemUTC());

        assertThatThrownBy(() -> quota.charge(units)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> quota.ensureAvailable(units)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void concurrentChargesNeverExceedTheBudget() throws Exception {
        QuotaTracker quota = new QuotaTracker(1_000, Clock.systemUTC());
        AtomicInteger accepted = new AtomicInteger();
        ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            for (int i = 0; i < 400; i++) {
                pool.submit(() -> {
                    try {
                        quota.charge(10);
                        accepted.incrementAndGet();
                    } catch (QuotaBudgetExceededException expected) {
                        // rejected once the budget is gone
                    }
                });
            }
        } finally {
            pool.shutdown();
            assertThat(pool.awaitTermination(10, java.util.concurrent.TimeUnit.SECONDS)).isTrue();
        }

        assertThat(accepted.get()).isEqualTo(100);
        assertThat(quota.remaining()).isZero();
    }
}
