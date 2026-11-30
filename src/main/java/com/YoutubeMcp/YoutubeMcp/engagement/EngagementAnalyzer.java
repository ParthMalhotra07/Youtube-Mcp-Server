package com.YoutubeMcp.YoutubeMcp.engagement;

import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Summarizes channel, category and duration metadata for SRS FR-10. */
public final class EngagementAnalyzer {

    private EngagementAnalyzer() {
    }

    /** Counts each supplied video record once. Null or blank IDs and null durations are unknown. */
    public static Summary summarize(List<Video> videos) {
        Objects.requireNonNull(videos, "videos");
        Map<String, Long> channels = new HashMap<>();
        Map<String, Long> categories = new HashMap<>();
        Map<DurationBand, Long> durations = new EnumMap<>(DurationBand.class);
        long unknownChannels = 0;
        long unknownCategories = 0;

        for (DurationBand band : DurationBand.values()) {
            durations.put(band, 0L);
        }
        for (Video video : videos) {
            if (hasId(video.channelId())) {
                channels.merge(video.channelId(), 1L, Long::sum);
            } else {
                unknownChannels++;
            }
            if (hasId(video.categoryId())) {
                categories.merge(video.categoryId(), 1L, Long::sum);
            } else {
                unknownCategories++;
            }
            durations.merge(durationBand(video.durationSeconds()), 1L, Long::sum);
        }

        return new Summary(videos.size(), rank(channels), rank(categories),
                Map.copyOf(durations), unknownChannels, unknownCategories);
    }

    private static boolean hasId(String id) {
        return id != null && !id.isBlank();
    }

    private static List<Count> rank(Map<String, Long> counts) {
        return counts.entrySet().stream()
                .map(entry -> new Count(entry.getKey(), entry.getValue()))
                .sorted(Comparator.comparingLong(Count::videos).reversed().thenComparing(Count::id))
                .toList();
    }

    private static DurationBand durationBand(Long seconds) {
        if (seconds == null) {
            return DurationBand.UNKNOWN;
        }
        if (seconds < 5 * 60) {
            return DurationBand.UNDER_FIVE_MINUTES;
        }
        if (seconds < 20 * 60) {
            return DurationBand.FIVE_TO_UNDER_TWENTY_MINUTES;
        }
        return DurationBand.TWENTY_MINUTES_OR_MORE;
    }

    public enum DurationBand {
        UNDER_FIVE_MINUTES,
        FIVE_TO_UNDER_TWENTY_MINUTES,
        TWENTY_MINUTES_OR_MORE,
        UNKNOWN
    }

    public record Video(String channelId, String categoryId, Long durationSeconds) {
        public Video {
            if (durationSeconds != null && durationSeconds < 0) {
                throw new IllegalArgumentException("durationSeconds must be non-negative");
            }
        }
    }

    public record Count(String id, long videos) {
    }

    public record Summary(int totalVideos, List<Count> channels, List<Count> categories,
                          Map<DurationBand, Long> durationDistribution,
                          long unknownChannels, long unknownCategories) {
    }
}
