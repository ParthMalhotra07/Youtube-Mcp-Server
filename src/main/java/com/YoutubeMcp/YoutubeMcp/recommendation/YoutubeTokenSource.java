package com.YoutubeMcp.YoutubeMcp.recommendation;

/** Internal credential boundary; implementations must resolve the current principal. */
@FunctionalInterface
public interface YoutubeTokenSource {
    String accessToken();
}
