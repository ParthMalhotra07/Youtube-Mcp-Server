package com.YoutubeMcp.YoutubeMcp.engagement;

import com.YoutubeMcp.YoutubeMcp.engagement.EngagementAnalyzer.Video;
import com.YoutubeMcp.YoutubeMcp.engagement.EngagementTrends.DateBasis;
import com.YoutubeMcp.YoutubeMcp.engagement.EngagementTrends.DatedRecord;
import com.YoutubeMcp.YoutubeMcp.engagement.EngagementTrends.Period;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Account metadata summary with source coverage and both date-based comparisons (FR-10 to FR-12). */
public record EngagementReport(EngagementAnalyzer.Summary summary, Coverage likedVideosCoverage,
                               Coverage playlistItemsCoverage, EngagementTrends.Report publications,
                               EngagementTrends.Report playlistAdditions) {

    /**
     * Counts each video ID once in the summary and publication trend. Each retrieved
     * playlist entry contributes independently to the playlist addition trend.
     */
    public static EngagementReport analyze(Source likedVideos, Source playlistItems, Period earlier, Period later) {
        Objects.requireNonNull(likedVideos, "likedVideos");
        Objects.requireNonNull(playlistItems, "playlistItems");
        Map<String, VideoRecord> uniqueVideos = new LinkedHashMap<>();
        likedVideos.records().forEach(record -> uniqueVideos.merge(record.videoId(), record, VideoRecord::merge));
        playlistItems.records().forEach(record -> uniqueVideos.merge(record.videoId(), record, VideoRecord::merge));

        var summary = EngagementAnalyzer.summarize(uniqueVideos.values().stream().map(VideoRecord::metadata).toList());
        var publicationDates = uniqueVideos.values().stream()
                .map(record -> new DatedRecord(record.videoPublishedAt(), null)).toList();
        var additionDates = playlistItems.records().stream()
                .map(record -> new DatedRecord(null, record.playlistItemAddedAt())).toList();
        return new EngagementReport(summary, likedVideos.coverage(), playlistItems.coverage(),
                EngagementTrends.compare(publicationDates, DateBasis.VIDEO_PUBLISHED_AT, earlier, later),
                EngagementTrends.compare(additionDates, DateBasis.PLAYLIST_ITEM_ADDED_AT, earlier, later));
    }

    public enum Coverage {
        AVAILABLE,
        EMPTY,
        INACCESSIBLE,
        PARTIAL
    }

    public record Source(Coverage coverage, List<VideoRecord> records) {
        public Source {
            Objects.requireNonNull(coverage, "coverage");
            records = List.copyOf(records);
            if ((coverage == Coverage.EMPTY || coverage == Coverage.INACCESSIBLE) && !records.isEmpty()) {
                throw new IllegalArgumentException("Empty or inaccessible sources cannot contain records");
            }
            if (coverage == Coverage.AVAILABLE && records.isEmpty()) {
                throw new IllegalArgumentException("Use EMPTY for a successfully retrieved empty source");
            }
        }
    }

    public record VideoRecord(String videoId, Video metadata, Instant videoPublishedAt, Instant playlistItemAddedAt) {
        public VideoRecord {
            if (videoId == null || videoId.isBlank()) {
                throw new IllegalArgumentException("videoId is required");
            }
            Objects.requireNonNull(metadata, "metadata");
        }

        private VideoRecord merge(VideoRecord other) {
            var combined = new Video(
                    hasValue(metadata.channelId()) ? metadata.channelId() : other.metadata.channelId(),
                    hasValue(metadata.categoryId()) ? metadata.categoryId() : other.metadata.categoryId(),
                    metadata.durationSeconds() != null ? metadata.durationSeconds() : other.metadata.durationSeconds());
            Instant publishedAt = videoPublishedAt != null ? videoPublishedAt : other.videoPublishedAt;
            return new VideoRecord(videoId, combined, publishedAt, null);
        }

        private static boolean hasValue(String value) {
            return value != null && !value.isBlank();
        }
    }
}
