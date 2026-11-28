package com.YoutubeMcp.YoutubeMcp.recommendation;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.LongSupplier;

/** Short-lived cache for public candidate metadata; profile text is not retained. */
final class RecommendationCandidateCache {
    private static final long TTL_NANOS = java.time.Duration.ofHours(1).toNanos();
    private static final int MAX_ENTRIES = 128;

    private final Map<String, Entry> entries = new HashMap<>();
    private final byte[] salt = new byte[32];
    private final LongSupplier ticker;

    RecommendationCandidateCache() {
        this(System::nanoTime);
    }

    RecommendationCandidateCache(LongSupplier ticker) {
        this.ticker = ticker;
        new SecureRandom().nextBytes(salt);
    }

    synchronized Optional<List<VideoMetadata>> find(String query) {
        String key = key(query);
        var entry = entries.get(key);
        if (entry == null) return Optional.empty();
        if (ticker.getAsLong() - entry.createdAtNanos() >= TTL_NANOS) {
            entries.remove(key);
            return Optional.empty();
        }
        return Optional.of(entry.videos());
    }

    synchronized void put(String query, List<VideoMetadata> videos) {
        long now = ticker.getAsLong();
        entries.entrySet().removeIf(entry -> now - entry.getValue().createdAtNanos() >= TTL_NANOS);
        String key = key(query);
        if (!entries.containsKey(key) && entries.size() >= MAX_ENTRIES) {
            entries.remove(entries.keySet().iterator().next());
        }
        entries.put(key, new Entry(now, List.copyOf(videos)));
    }

    synchronized void clear() {
        entries.clear();
        Arrays.fill(salt, (byte) 0);
        new SecureRandom().nextBytes(salt);
    }

    private String key(String query) {
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            digest.update(salt);
            return HexFormat.of().formatHex(digest.digest(query.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is not available", impossible);
        }
    }

    private record Entry(long createdAtNanos, List<VideoMetadata> videos) { }
}
