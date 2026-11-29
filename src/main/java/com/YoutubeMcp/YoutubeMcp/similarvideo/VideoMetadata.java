package com.YoutubeMcp.YoutubeMcp.similarvideo;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Public metadata of one video, as needed for similarity scoring. A null duration means
 * the duration is unknown, not zero.
 */
public record VideoMetadata(
        String id,
        String title,
        String description,
        List<String> tags,
        String categoryId,
        String channelId,
        String channelTitle,
        Instant publishedAt,
        Duration duration,
        String defaultLanguage) {
}
