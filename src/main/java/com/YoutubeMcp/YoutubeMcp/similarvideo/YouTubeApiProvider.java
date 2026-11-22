package com.YoutubeMcp.YoutubeMcp.similarvideo;

import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** {@link YouTubeProvider} backed by the YouTube Data API {@code videos.list} endpoint (1 quota unit). */
public class YouTubeApiProvider implements YouTubeProvider {

    static final String BASE_URL = "https://www.googleapis.com/youtube/v3";

    private static final String FIELDS =
            "items(id,snippet(title,description,tags,categoryId,channelId,channelTitle,publishedAt,defaultLanguage),"
                    + "contentDetails(duration))";
    private static final Set<String> QUOTA_REASONS = Set.of("quotaExceeded", "dailyLimitExceeded");
    private static final Set<String> RATE_REASONS = Set.of("rateLimitExceeded", "userRateLimitExceeded");
    private static final Set<String> KEY_REASONS = Set.of("keyInvalid", "keyExpired", "badRequest.keyInvalid");
    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private final RestClient restClient;

    public YouTubeApiProvider(RestClient restClient) {
        this.restClient = restClient;
    }

    @Override
    public VideoMetadata getVideo(String videoId) {
        JsonNode response;
        try {
            response = restClient.get()
                    .uri(uri -> uri.path("/videos")
                            .queryParam("part", "snippet,contentDetails")
                            .queryParam("id", videoId)
                            .queryParam("fields", FIELDS)
                            .build())
                    .retrieve()
                    .body(JsonNode.class);
        } catch (RestClientResponseException e) {
            throw classify(e);
        } catch (ResourceAccessException e) {
            throw new YouTubeApiException(ErrorCode.NETWORK_ERROR, e);
        } catch (RestClientException e) {
            throw new YouTubeApiException(ErrorCode.INVALID_RESPONSE, e);
        }

        if (response == null || !response.path("items").isArray()) {
            throw new YouTubeApiException(ErrorCode.INVALID_RESPONSE);
        }
        JsonNode items = response.get("items");
        if (items.isEmpty()) {
            throw new VideoUnavailableException();
        }
        JsonNode item = items.get(0);
        if (!item.isObject() || !item.path("snippet").isObject()) {
            throw new YouTubeApiException(ErrorCode.INVALID_RESPONSE);
        }
        return toMetadata(videoId, item);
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
        } else if (status == 404) {
            code = ErrorCode.VIDEO_UNAVAILABLE;
        } else if (status == 401 || status == 403) {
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
            for (JsonNode error : MAPPER.readTree(body).path("error").path("errors")) {
                reasons.add(error.path("reason").asString(""));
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
