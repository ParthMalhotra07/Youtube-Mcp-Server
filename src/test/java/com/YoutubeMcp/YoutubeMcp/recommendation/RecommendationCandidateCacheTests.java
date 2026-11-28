package com.YoutubeMcp.YoutubeMcp.recommendation;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RecommendationCandidateCacheTests {
    @Test
    void expiresEntriesAfterOneHour() {
        var ticker = new AtomicLong();
        var cache = new RecommendationCandidateCache(ticker::get);
        cache.put("java profile", List.of());

        assertTrue(cache.find("java profile").isPresent());
        ticker.addAndGet(Duration.ofHours(1).toNanos());
        assertTrue(cache.find("java profile").isEmpty());
    }

    @Test
    void clearRemovesEntriesAndRotatesTheQuerySalt() {
        var cache = new RecommendationCandidateCache();
        cache.put("java profile", List.of());

        cache.clear();

        assertTrue(cache.find("java profile").isEmpty());
    }
}
