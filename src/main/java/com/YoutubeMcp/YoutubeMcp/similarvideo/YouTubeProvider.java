package com.YoutubeMcp.YoutubeMcp.similarvideo;

/**
 * Boundary between similar-video discovery and the YouTube Data API (NFR-Q03), so the
 * rest of the feature can be tested with a fake provider and no network.
 */
public interface YouTubeProvider {

    VideoMetadata getVideo(String videoId);
}
