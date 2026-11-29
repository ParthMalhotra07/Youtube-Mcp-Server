package com.YoutubeMcp.YoutubeMcp.similarvideo;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * YouTube Data API settings for similar-video discovery. Feature 4.1 reads only public
 * data, so a restricted API key is enough (NFR-SEC01). The key comes from the
 * {@code YOUTUBE_API_KEY} environment variable and is never committed.
 */
@ConfigurationProperties("youtube")
public record YouTubeProperties(String apiKey, Duration connectTimeout, Duration readTimeout) {

    static final Duration DEFAULT_CONNECT_TIMEOUT = Duration.ofSeconds(5);
    static final Duration DEFAULT_READ_TIMEOUT = Duration.ofSeconds(10);

    public YouTubeProperties {
        connectTimeout = connectTimeout == null ? DEFAULT_CONNECT_TIMEOUT : connectTimeout;
        readTimeout = readTimeout == null ? DEFAULT_READ_TIMEOUT : readTimeout;
    }

    /** Keeps the key out of logs and error output (NFR-SEC02). */
    @Override
    public String toString() {
        return "YouTubeProperties[apiKey=" + (apiKey == null || apiKey.isBlank() ? "<unset>" : "<redacted>")
                + ", connectTimeout=" + connectTimeout + ", readTimeout=" + readTimeout + "]";
    }
}
