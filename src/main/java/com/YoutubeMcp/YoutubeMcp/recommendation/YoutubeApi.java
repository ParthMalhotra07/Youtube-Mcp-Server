package com.YoutubeMcp.YoutubeMcp.recommendation;

import java.util.Map;
import tools.jackson.databind.JsonNode;

/** Mockable HTTPS transport for official YouTube endpoints. */
@FunctionalInterface
public interface YoutubeApi {
    JsonNode get(String endpoint, Map<String, String> parameters, String accessToken);

    default JsonNode post(String endpoint, Map<String, String> parameters, String accessToken, Map<String, ?> body) {
        throw new UnsupportedOperationException("This transport does not support playlist writes");
    }
}
