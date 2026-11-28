package com.YoutubeMcp.YoutubeMcp.recommendation;

import java.util.Map;
import tools.jackson.databind.JsonNode;

/** Mockable HTTPS transport for official YouTube read endpoints. */
@FunctionalInterface
public interface YoutubeApi {
    JsonNode get(String endpoint, Map<String, String> parameters, String accessToken);
}
