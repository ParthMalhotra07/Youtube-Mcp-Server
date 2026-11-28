package com.YoutubeMcp.YoutubeMcp.recommendation;

import java.util.Map;
import java.util.Set;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

public final class YoutubeHttpApi implements YoutubeApi {
    private static final Set<String> ENDPOINTS = Set.of("videos", "subscriptions", "playlists", "playlistItems", "search");
    private final RestClient client;
    private final ObjectMapper mapper;

    public YoutubeHttpApi(RestClient client, ObjectMapper mapper) {
        this.client = client;
        this.mapper = mapper;
    }

    @Override
    public JsonNode get(String endpoint, Map<String, String> parameters, String accessToken) {
        if (!ENDPOINTS.contains(endpoint)) throw new IllegalArgumentException("Unsupported YouTube endpoint");
        if (accessToken == null || accessToken.isBlank()) {
            throw new RecommendationException(RecommendationException.Code.AUTH_REQUIRED);
        }
        var uri = UriComponentsBuilder.fromUriString("https://www.googleapis.com/youtube/v3/" + endpoint);
        parameters.forEach(uri::queryParam);
        try {
            return client.get().uri(uri.build().encode().toUri())
                .headers(headers -> headers.setBearerAuth(accessToken))
                .exchange((request, response) -> {
                    int status = response.getStatusCode().value();
                    var body = response.getBody().readNBytes(2_000_001);
                    JsonNode json = null;
                    if (body.length <= 2_000_000) {
                        try { json = mapper.readTree(body); } catch (RuntimeException ignored) { /* sanitised below */ }
                    }
                    if (status < 200 || status >= 300) throw classify(status, json);
                    if (json == null || !json.isObject() || !json.path("items").isArray()) {
                        throw new RecommendationException(RecommendationException.Code.INVALID_RESPONSE);
                    }
                    return json;
                });
        } catch (RecommendationException failure) {
            throw failure;
        } catch (RuntimeException failure) {
            throw new RecommendationException(RecommendationException.Code.NETWORK_ERROR);
        }
    }

    private RecommendationException classify(int status, JsonNode json) {
        var reasons = new java.util.HashSet<String>();
        if (json != null) {
            for (var error : json.path("error").path("errors")) {
                reasons.add(error.path("reason").asString(""));
            }
        }
        var code = RecommendationException.Code.API_ERROR;
        // Google also returns youtubeSignupRequired with HTTP 401: reason takes precedence.
        if (reasons.contains("youtubeSignupRequired")) {
            code = RecommendationException.Code.NO_YOUTUBE_CHANNEL;
        } else if (status == 401 || reasons.contains("insufficientPermissions") || reasons.contains("authError")) {
            code = RecommendationException.Code.AUTH_REQUIRED;
        } else if (reasons.contains("quotaExceeded") || reasons.contains("dailyLimitExceeded")) {
            code = RecommendationException.Code.QUOTA_EXCEEDED;
        } else if (status == 429 || reasons.contains("rateLimitExceeded") || reasons.contains("userRateLimitExceeded")) {
            code = RecommendationException.Code.RATE_LIMITED;
        } else if (status >= 500) {
            code = RecommendationException.Code.UPSTREAM_UNAVAILABLE;
        } else if (status == 404 || reasons.contains("playlistOperationUnsupported")
                || (status == 403 && (reasons.contains("forbidden") || reasons.contains("watchLaterNotAccessible")
                || reasons.contains("playlistItemsNotAccessible") || reasons.contains("subscriptionForbidden")))) {
            code = RecommendationException.Code.SOURCE_INACCESSIBLE;
        }
        return new RecommendationException(code);
    }
}
