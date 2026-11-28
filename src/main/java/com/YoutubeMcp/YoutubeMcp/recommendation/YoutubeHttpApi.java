package com.YoutubeMcp.YoutubeMcp.recommendation;

import java.net.URI;
import java.util.Map;
import java.util.Set;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

public final class YoutubeHttpApi implements YoutubeApi {
    private static final Set<String> ENDPOINTS = Set.of("videos", "subscriptions", "playlists", "playlistItems", "search", "channels", "videoCategories");
    private final RestClient client;
    private final ObjectMapper mapper;

    public YoutubeHttpApi(RestClient client, ObjectMapper mapper) {
        this.client = client;
        this.mapper = mapper;
    }

    @Override
    public JsonNode get(String endpoint, Map<String, String> parameters, String accessToken) {
        if (!ENDPOINTS.contains(endpoint)) throw new IllegalArgumentException("Unsupported YouTube endpoint");
        var request = client.get().uri(uri(endpoint, parameters));
        return exchange(request, accessToken, false);
    }

    @Override
    public JsonNode post(String endpoint, Map<String, String> parameters, String accessToken, Map<String, ?> body) {
        if (!Set.of("playlists", "playlistItems").contains(endpoint)) {
            throw new IllegalArgumentException("Unsupported YouTube write endpoint");
        }
        var request = client.post().uri(uri(endpoint, parameters)).contentType(MediaType.APPLICATION_JSON).body(body);
        return exchange(request, accessToken, true);
    }

    private URI uri(String endpoint, Map<String, String> parameters) {
        var uri = UriComponentsBuilder.fromUriString("https://www.googleapis.com/youtube/v3/" + endpoint);
        var variables = new java.util.LinkedHashMap<String, String>();
        parameters.forEach((name, value) -> {
            uri.queryParam(name, "{" + name + "}");
            variables.put(name, value);
        });
        return uri.encode().buildAndExpand(variables).toUri();
    }

    private JsonNode exchange(RestClient.RequestHeadersSpec<?> request, String accessToken, boolean write) {
        if (accessToken == null || accessToken.isBlank()) {
            throw new RecommendationException(RecommendationException.Code.AUTH_REQUIRED);
        }
        try {
            return request.headers(headers -> headers.setBearerAuth(accessToken))
                .exchange((sent, response) -> {
                    int status = response.getStatusCode().value();
                    var body = response.getBody().readNBytes(2_000_001);
                    JsonNode json = null;
                    if (body.length <= 2_000_000) {
                        try { json = mapper.readTree(body); } catch (RuntimeException ignored) { /* sanitised below */ }
                    }
                    if (status < 200 || status >= 300) throw classify(status, json);
                    boolean validShape = json != null && json.isObject()
                            && (write ? json.path("id").isString() && !json.path("id").asString().isBlank()
                                      : json.path("items").isArray());
                    if (!validShape) {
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
