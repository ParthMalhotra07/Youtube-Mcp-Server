package com.YoutubeMcp.YoutubeMcp.similarvideo;

import java.net.URI;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** {@link YouTubeProvider} backed by the YouTube Data API ({@code videos.list} and {@code search.list}). */
public class YouTubeApiProvider implements YouTubeProvider {

    static final String BASE_URL = "https://www.googleapis.com/youtube/v3";

    private static final String VIDEO_FIELDS =
            "items(id,snippet(title,description,tags,categoryId,channelId,channelTitle,publishedAt,defaultLanguage),"
                    + "contentDetails(duration))";
    private static final String SEARCH_FIELDS = "items(id(videoId))";
    private static final Set<String> QUOTA_REASONS = Set.of("quotaExceeded", "dailyLimitExceeded");
    private static final Set<String> RATE_REASONS = Set.of("rateLimitExceeded", "userRateLimitExceeded");
    /*
     * Google reports why a key was refused in two places: the classic error.errors[].reason and the newer
     * error.details[].reason (ErrorInfo). Both are read. The reason names are from Google's documentation and
     * error samples and are confirmed only once a live call fails for that reason.
     */
    private static final Set<String> KEY_REASONS =
            Set.of("keyInvalid", "keyExpired", "badRequest.keyInvalid", "API_KEY_INVALID", "API_KEY_EXPIRED");
    private static final Set<String> KEY_RESTRICTED_REASONS = Set.of("ipRefererBlocked", "API_KEY_SERVICE_BLOCKED",
            "API_KEY_IP_ADDRESS_BLOCKED", "API_KEY_HTTP_REFERRER_BLOCKED", "API_KEY_ANDROID_APP_BLOCKED",
            "API_KEY_IOS_APP_BLOCKED");
    private static final Set<String> NOT_ENABLED_REASONS = Set.of("accessNotConfigured", "SERVICE_DISABLED");
    private static final Set<String> AUTH_REASONS = Set.of("authError", "unauthorized", "ACCESS_TOKEN_EXPIRED",
            "CREDENTIALS_MISSING");
    /** Parameters that carry outside text (search text, ids) and so are always strictly encoded. */
    private static final Set<String> ENCODED_PARAMS = Set.of("q", "id");
    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private final RestClient restClient;

    public YouTubeApiProvider(RestClient restClient) {
        this.restClient = restClient;
    }

    @Override
    public VideoMetadata getVideo(String videoId) {
        JsonNode items = items(get("/videos", videoParams(videoId)));
        if (items.isEmpty()) {
            throw new VideoUnavailableException();
        }
        JsonNode item = items.get(0);
        if (!item.isObject() || !item.path("snippet").isObject()) {
            throw new YouTubeApiException(ErrorCode.INVALID_RESPONSE);
        }
        return MetadataSanitizer.sanitize(toMetadata(videoId, item))
                .orElseThrow(() -> new YouTubeApiException(ErrorCode.INVALID_RESPONSE));
    }

    @Override
    public List<String> searchVideoIds(String query, int maxResults) {
        Map<String, String> params = new LinkedHashMap<>();
        params.put("part", "id");
        params.put("type", "video");
        params.put("q", query);
        params.put("maxResults", String.valueOf(maxResults));
        params.put("fields", SEARCH_FIELDS);

        List<String> ids = new ArrayList<>();
        for (JsonNode item : items(get("/search", params))) {
            JsonNode videoId = item.path("id").path("videoId");
            if (videoId.isString()) {
                ids.add(videoId.asString());
            }
        }
        return ids;
    }

    @Override
    public List<VideoMetadata> getVideos(List<String> videoIds) {
        List<VideoMetadata> videos = new ArrayList<>();
        for (JsonNode item : items(get("/videos", videoParams(String.join(",", videoIds))))) {
            if (item.isObject() && item.path("snippet").isObject()) {
                MetadataSanitizer.sanitize(toMetadata(null, item)).ifPresent(videos::add);
            }
        }
        return videos;
    }

    private static Map<String, String> videoParams(String ids) {
        Map<String, String> params = new LinkedHashMap<>();
        params.put("part", "snippet,contentDetails");
        params.put("id", ids);
        params.put("fields", VIDEO_FIELDS);
        return params;
    }

    /**
     * Calls the API and maps every failure to a {@link YouTubeApiException}. Parameters in
     * {@link #ENCODED_PARAMS} are sent as URI variables so they are strictly encoded: text taken
     * from video titles and tags must never be able to add or change query parameters.
     */
    private JsonNode get(String path, Map<String, String> params) {
        try {
            return restClient.get()
                    .uri(uriBuilder -> {
                        Map<String, String> variables = new LinkedHashMap<>();
                        params.forEach((name, value) -> {
                            if (ENCODED_PARAMS.contains(name)) {
                                uriBuilder.queryParam(name, "{" + name + "}");
                                variables.put(name, value);
                            } else {
                                uriBuilder.queryParam(name, value);
                            }
                        });
                        URI uri = uriBuilder.path(path).build(variables);
                        return uri;
                    })
                    .retrieve()
                    .body(JsonNode.class);
        } catch (RestClientResponseException e) {
            throw classify(e);
        } catch (ResourceAccessException e) {
            throw new YouTubeApiException(ErrorCode.NETWORK_ERROR, e);
        } catch (RestClientException e) {
            throw new YouTubeApiException(ErrorCode.INVALID_RESPONSE, e);
        }
    }

    private static JsonNode items(JsonNode response) {
        if (response == null || !response.path("items").isArray()) {
            throw new YouTubeApiException(ErrorCode.INVALID_RESPONSE);
        }
        return response.get("items");
    }

    /** Maps an HTTP failure to an error code using the status and the error reason Google reports. */
    private static YouTubeApiException classify(RestClientResponseException e) {
        int status = e.getStatusCode().value();
        Set<String> reasons = reasons(e.getResponseBodyAsString());
        ErrorCode code;
        if (reasons.stream().anyMatch(QUOTA_REASONS::contains)) {
            code = ErrorCode.QUOTA_EXCEEDED;
        } else if (status == 429 || reasons.stream().anyMatch(RATE_REASONS::contains)) {
            code = ErrorCode.RATE_LIMITED;
        } else if (reasons.stream().anyMatch(KEY_REASONS::contains)) {
            code = ErrorCode.API_KEY_INVALID;
        } else if (reasons.stream().anyMatch(KEY_RESTRICTED_REASONS::contains)) {
            code = ErrorCode.API_KEY_RESTRICTED;
        } else if (reasons.stream().anyMatch(NOT_ENABLED_REASONS::contains)) {
            code = ErrorCode.API_NOT_ENABLED;
        } else if (status == 401 || reasons.stream().anyMatch(AUTH_REASONS::contains)) {
            // expired or missing credentials, including an OAuth token if one is ever used (NFR-SEC07)
            code = ErrorCode.AUTHENTICATION_FAILED;
        } else if (status == 404) {
            code = ErrorCode.VIDEO_UNAVAILABLE;
        } else if (status == 403) {
            code = ErrorCode.ACCESS_DENIED;
        } else if (status == 400) {
            code = ErrorCode.BAD_REQUEST;
        } else if (status >= 500) {
            code = ErrorCode.UPSTREAM_UNAVAILABLE;
        } else {
            code = ErrorCode.API_ERROR;
        }
        return new YouTubeApiException(code, e);
    }

    private static Set<String> reasons(String body) {
        Set<String> reasons = new HashSet<>();
        try {
            JsonNode error = MAPPER.readTree(body).path("error");
            for (JsonNode item : error.path("errors")) {
                reasons.add(item.path("reason").asString(""));
            }
            for (JsonNode detail : error.path("details")) {
                reasons.add(detail.path("reason").asString(""));
            }
        } catch (RuntimeException ignored) {
            // body is not JSON: fall back to the status code alone
        }
        return reasons;
    }

    private static VideoMetadata toMetadata(String requestedId, JsonNode item) {
        JsonNode snippet = item.get("snippet");
        List<String> tags = new ArrayList<>();
        for (JsonNode tag : snippet.path("tags")) {
            if (tag.isString()) {
                tags.add(tag.asString());
            }
        }
        String id = text(item, "id");
        return new VideoMetadata(
                id == null ? requestedId : id,
                orEmpty(text(snippet, "title")),
                orEmpty(text(snippet, "description")),
                List.copyOf(tags),
                text(snippet, "categoryId"),
                text(snippet, "channelId"),
                text(snippet, "channelTitle"),
                instant(text(snippet, "publishedAt")),
                DurationParser.parse(text(item.path("contentDetails"), "duration")).orElse(null),
                text(snippet, "defaultLanguage"));
    }

    /** Missing or non-text fields are unknown (null), never an invented value. */
    private static String text(JsonNode node, String field) {
        JsonNode value = node.path(field);
        return value.isString() ? value.asString() : null;
    }

    private static String orEmpty(String value) {
        return value == null ? "" : value;
    }

    private static Instant instant(String value) {
        if (value == null) {
            return null;
        }
        try {
            return Instant.parse(value);
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
