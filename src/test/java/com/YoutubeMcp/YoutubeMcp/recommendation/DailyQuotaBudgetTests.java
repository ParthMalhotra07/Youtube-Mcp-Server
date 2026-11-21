package com.YoutubeMcp.YoutubeMcp.recommendation;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class DailyQuotaBudgetTests {
    @TempDir Path directory;
    private final Clock clock = Clock.fixed(Instant.parse("2026-11-21T06:00:00Z"), ZoneOffset.UTC);

    @Test
    void reservesUpfrontAndPersistsAcrossInstances() {
        var state = directory.resolve("quota.properties");
        var budget = new DailyQuotaBudget(10, state, clock);
        var reservation = budget.reserve(9);
        for (int i = 0; i < 9; i++) reservation.beforeCall();
        assertEquals(RecommendationException.Code.QUOTA_EXCEEDED,
                assertThrows(RecommendationException.class, reservation::beforeCall).code());
        var restarted = new DailyQuotaBudget(10, state, clock);
        assertThrows(RecommendationException.class, () -> restarted.reserve(2));
        assertDoesNotThrow(() -> restarted.reserve(1));
    }

    @Test
    void resetsAtPacificMidnightRatherThanUtcMidnight() {
        var state = directory.resolve("quota.properties");
        var before = Clock.fixed(Instant.parse("2026-11-21T07:59:59Z"), ZoneOffset.UTC);
        new DailyQuotaBudget(1, state, before).reserve(1);
        var after = Clock.fixed(Instant.parse("2026-11-21T08:00:00Z"), ZoneOffset.UTC);
        assertDoesNotThrow(() -> new DailyQuotaBudget(1, state, after).reserve(1));
    }

    @Test
    void failsClosedForCorruptQuotaState() throws Exception {
        var state = directory.resolve("quota.properties");
        Files.writeString(state, "not valid quota data");
        assertEquals(RecommendationException.Code.QUOTA_STATE_UNAVAILABLE,
                assertThrows(RecommendationException.class, () -> new DailyQuotaBudget(10, state, clock).reserve(1)).code());
    }
}
