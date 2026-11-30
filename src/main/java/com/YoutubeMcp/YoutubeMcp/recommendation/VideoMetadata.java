package com.YoutubeMcp.YoutubeMcp.recommendation;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

/** API metadata only; null optional fields mean unknown, not empty or zero. */
public record VideoMetadata(String videoId, String title, String description,
                            List<String> tags, String categoryId, String channelId,
                            String channelTitle, Long durationSeconds, String language, Instant publishedAt) {
    public VideoMetadata(String videoId, String title, String description, List<String> tags, String categoryId,
                         String channelId, String channelTitle, Long durationSeconds, String language) {
        this(videoId, title, description, tags, categoryId, channelId, channelTitle, durationSeconds, language, null);
    }

    public VideoMetadata {
        Objects.requireNonNull(videoId, "videoId");
        if (videoId.isBlank()) {
            throw new IllegalArgumentException("videoId must not be blank");
        }
        tags = tags == null ? null : List.copyOf(tags);
        if (durationSeconds != null && durationSeconds < 0) {
            throw new IllegalArgumentException("durationSeconds must not be negative");
        }
    }

    public String url() {
        return "https://www.youtube.com/watch?v=" + videoId;
    }
}
