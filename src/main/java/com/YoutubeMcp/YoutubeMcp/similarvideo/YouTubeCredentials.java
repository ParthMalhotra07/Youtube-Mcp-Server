package com.YoutubeMcp.YoutubeMcp.similarvideo;

import org.springframework.http.HttpHeaders;

/**
 * How requests to the YouTube Data API are authenticated. Feature 4.1 reads only public data,
 * so an API key is enough ({@link ApiKeyCredentials}). Features that act for a signed-in user
 * can provide an OAuth bearer implementation without changing any caller.
 *
 * <p>{@link #apply} runs for every request, so an implementation can supply a fresh token each
 * time.
 */
public interface YouTubeCredentials {

    void apply(HttpHeaders headers);
}
