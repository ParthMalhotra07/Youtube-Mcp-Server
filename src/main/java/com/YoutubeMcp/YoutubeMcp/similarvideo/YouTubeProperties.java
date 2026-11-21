package com.YoutubeMcp.YoutubeMcp.similarvideo;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * YouTube Data API settings for similar-video discovery. Feature 4.1 reads only public
 * data, so a restricted API key is enough (NFR-SEC01). The key comes from the
 * {@code YOUTUBE_API_KEY} environment variable and is never committed.
 */
@ConfigurationProperties("youtube")
public record YouTubeProperties(String apiKey) {

    /** Keeps the key out of logs and error output (NFR-SEC02). */
    @Override
    public String toString() {
        return "YouTubeProperties[apiKey=" + (apiKey == null || apiKey.isBlank() ? "<unset>" : "<redacted>") + "]";
    }
}
