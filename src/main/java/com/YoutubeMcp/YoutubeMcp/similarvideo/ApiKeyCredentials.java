package com.YoutubeMcp.YoutubeMcp.similarvideo;

import org.springframework.http.HttpHeaders;

/**
 * API-key authentication. The key is sent in the {@code x-goog-api-key} header, never in the
 * URL, so it cannot leak through logged URLs or exception messages (SRS 3.4). It is never
 * printed: {@link #toString()} is redacted.
 */
public final class ApiKeyCredentials implements YouTubeCredentials {

    static final String HEADER = "x-goog-api-key";

    private final String apiKey;

    public ApiKeyCredentials(String apiKey) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalArgumentException("API key must not be blank");
        }
        this.apiKey = apiKey;
    }

    @Override
    public void apply(HttpHeaders headers) {
        headers.set(HEADER, apiKey);
    }

    @Override
    public String toString() {
        return "ApiKeyCredentials[apiKey=<redacted>]";
    }
}
