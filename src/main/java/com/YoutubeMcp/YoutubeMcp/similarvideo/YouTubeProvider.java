package com.YoutubeMcp.YoutubeMcp.similarvideo;

import java.util.List;

/**
 * Boundary between similar-video discovery and the YouTube Data API (NFR-Q03), so the
 * rest of the feature can be tested with a fake provider and no network.
 */
public interface YouTubeProvider {

    /** Fetches one video (1 quota unit). */
    VideoMetadata getVideo(String videoId);

    /** Searches for videos matching the text and returns their ids (100 quota units). */
    List<String> searchVideoIds(String query, int maxResults);

    /** Fetches several videos in one call (1 quota unit, at most {@link #MAX_BATCH_SIZE} ids). */
    List<VideoMetadata> getVideos(List<String> videoIds);

    int MAX_BATCH_SIZE = 50;
}
