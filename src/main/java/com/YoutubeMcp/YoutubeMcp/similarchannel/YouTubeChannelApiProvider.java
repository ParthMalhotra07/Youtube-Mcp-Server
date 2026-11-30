package com.YoutubeMcp.YoutubeMcp.similarchannel;

import com.YoutubeMcp.YoutubeMcp.similarvideo.CredentialsInterceptor;
import com.YoutubeMcp.YoutubeMcp.similarvideo.YouTubeCredentials;
import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * {@link ChannelProvider} backed by the official YouTube Data API v3
 * ({@code channels.list} and {@code search.list}).
 */
public class YouTubeChannelApiProvider implements ChannelProvider {

    public static final String BASE_URL = "https://www.googleapis.com/youtube/v3";

    private static final String CHANNEL_FIELDS =
            "items(id,snippet(title,description,defaultLanguage,country),"
                    + "topicDetails(topicCategories),statistics(subscriberCount,videoCount))";
    private static final String SEARCH_FIELDS = "items(id(channelId))";

    private static final Set<String> QUOTA_REASONS = Set.of("quotaExceeded", "dailyLimitExceeded");
    private static final Set<String> RATE_REASONS = Set.of("rateLimitExceeded", "userRateLimitExceeded");
    private static final Set<String> KEY_REASONS =
            Set.of("keyInvalid", "keyExpired", "badRequest.keyInvalid", "API_KEY_INVALID", "API_KEY_EXPIRED");
    private static final Set<String> KEY_RESTRICTED_REASONS = Set.of("ipRefererBlocked", "API_KEY_SERVICE_BLOCKED",
            "API_KEY_IP_ADDRESS_BLOCKED", "API_KEY_HTTP_REFERRER_BLOCKED");
    private static final Set<String> NOT_ENABLED_REASONS = Set.of("accessNotConfigured", "SERVICE_DISABLED");
    private static final Set<String> AUTH_REASONS = Set.of("authError", "unauthorized", "ACCESS_TOKEN_EXPIRED",
            "CREDENTIALS_MISSING");
    private static final Set<String> ENCODED_PARAMS = Set.of("forHandle", "forUsername", "id", "q");

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private final RestClient restClient;

    public YouTubeChannelApiProvider(RestClient restClient) {
        this.restClient = restClient;
    }

    @Override
    public ChannelMetadata getChannelById(String channelId) {
        return resolveChannel("id", channelId);
    }

    @Override
    public ChannelMetadata getChannelByHandle(String handle) {
        return resolveChannel("forHandle", handle.startsWith("@") ? handle : "@" + handle);
    }

    @Override
    public ChannelMetadata getChannelByUsername(String username) {
        return resolveChannel("forUsername", username);
    }

    private ChannelMetadata resolveChannel(String filter, String value) {
        Map<String, String> params = channelParams();
        params.put(filter, value);
        JsonNode items = items(get("/channels", params));
        if (items.isEmpty()) {
            throw new ChannelUnavailableException();
        }
        return parseSingle(items.get(0));
    }

    @Override
    public List<String> searchChannelIds(String query, int maxResults) {
        Map<String, String> params = new LinkedHashMap<>();
        params.put("part", "id");
        params.put("type", "channel");
        params.put("q", query);
        params.put("maxResults", String.valueOf(maxResults));
        params.put("fields", SEARCH_FIELDS);

        List<String> ids = new ArrayList<>();
        for (JsonNode item : items(get("/search", params))) {
            JsonNode channelId = item.path("id").path("channelId");
            if (channelId.isString()) {
                ids.add(channelId.asString());
            }
        }
        return ids;
    }

    @Override
    public List<ChannelMetadata> getChannels(List<String> channelIds) {
        if (channelIds.isEmpty()) {
            return List.of();
        }
        Map<String, String> params = channelParams();
        params.put("id", String.join(",", channelIds));
        List<ChannelMetadata> result = new ArrayList<>();
        for (JsonNode item : items(get("/channels", params))) {
            if (item.isObject() && item.path("snippet").isObject()) {
                ChannelMetadataSanitizer.sanitize(toMetadata(item)).ifPresent(result::add);
            }
        }
        return result;
    }

    private static ChannelMetadata parseSingle(JsonNode item) {
        if (!item.isObject() || !item.path("snippet").isObject()) {
            throw new ChannelApiException(ChannelErrorCode.INVALID_RESPONSE);
        }
        return ChannelMetadataSanitizer.sanitize(toMetadata(item))
                .orElseThrow(() -> new ChannelApiException(ChannelErrorCode.INVALID_RESPONSE));
    }

    private static Map<String, String> channelParams() {
        Map<String, String> params = new LinkedHashMap<>();
        params.put("part", "snippet,topicDetails,statistics");
        params.put("fields", CHANNEL_FIELDS);
        return params;
    }

    private static ChannelMetadata toMetadata(JsonNode item) {
        String id = textOrNull(item.path("id"));
        JsonNode snippet = item.path("snippet");
        String title = textOrNull(snippet.path("title"));
        String description = textOrNull(snippet.path("description"));
        String country = textOrNull(snippet.path("country"));
        String language = textOrNull(snippet.path("defaultLanguage"));

        List<String> topics = new ArrayList<>();
        JsonNode topicDetails = item.path("topicDetails").path("topicCategories");
        if (topicDetails.isArray()) {
            for (JsonNode t : topicDetails) {
                if (t.isString()) {
                    topics.add(t.asString());
                }
            }
        }

        JsonNode stats = item.path("statistics");
        Long subscribers = longOrNull(stats.path("subscriberCount"));
        Long videos = longOrNull(stats.path("videoCount"));

        return new ChannelMetadata(id, title, description,
                topics.isEmpty() ? List.of() : List.copyOf(topics),
                country, language, subscribers, videos);
    }

    private static String textOrNull(JsonNode node) {
        return node.isString() ? node.asString() : null;
    }

    private static Long longOrNull(JsonNode node) {
        if (node.isNumber()) {
            return node.asLong();
        }
        if (node.isString()) {
            try {
                return Long.parseLong(node.asString());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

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
            throw new ChannelApiException(ChannelErrorCode.NETWORK_ERROR, e);
        } catch (RestClientException e) {
            throw new ChannelApiException(ChannelErrorCode.INVALID_RESPONSE, e);
        }
    }

    private static JsonNode items(JsonNode response) {
        if (response == null || !response.path("items").isArray()) {
            throw new ChannelApiException(ChannelErrorCode.INVALID_RESPONSE);
        }
        return response.get("items");
    }

    private static ChannelApiException classify(RestClientResponseException e) {
        int status = e.getStatusCode().value();
        Set<String> reasons = reasons(e.getResponseBodyAsString());
        ChannelErrorCode code;
        if (reasons.stream().anyMatch(QUOTA_REASONS::contains)) {
            code = ChannelErrorCode.QUOTA_EXCEEDED;
        } else if (status == 429 || reasons.stream().anyMatch(RATE_REASONS::contains)) {
            code = ChannelErrorCode.RATE_LIMITED;
        } else if (reasons.stream().anyMatch(KEY_REASONS::contains)) {
            code = ChannelErrorCode.API_KEY_INVALID;
        } else if (reasons.stream().anyMatch(KEY_RESTRICTED_REASONS::contains)) {
            code = ChannelErrorCode.API_KEY_RESTRICTED;
        } else if (reasons.stream().anyMatch(NOT_ENABLED_REASONS::contains)) {
            code = ChannelErrorCode.API_NOT_ENABLED;
        } else if (status == 401 || reasons.stream().anyMatch(AUTH_REASONS::contains)) {
            code = ChannelErrorCode.AUTHENTICATION_FAILED;
        } else if (status == 403) {
            code = ChannelErrorCode.ACCESS_DENIED;
        } else if (status == 400) {
            code = ChannelErrorCode.BAD_REQUEST;
        } else if (status >= 500) {
            code = ChannelErrorCode.UPSTREAM_UNAVAILABLE;
        } else {
            code = ChannelErrorCode.API_ERROR;
        }
        return new ChannelApiException(code, e);
    }

    private static Set<String> reasons(String responseBody) {
        try {
            JsonNode body = MAPPER.readTree(responseBody);
            Set<String> all = new LinkedHashSet<>();
            JsonNode errors = body.path("error").path("errors");
            if (errors.isArray()) {
                for (JsonNode err : errors) {
                    JsonNode r = err.path("reason");
                    if (r.isString()) all.add(r.asString());
                }
            }
            JsonNode details = body.path("error").path("details");
            if (details.isArray()) {
                for (JsonNode d : details) {
                    JsonNode r = d.path("reason");
                    if (r.isString()) all.add(r.asString());
                }
            }
            return all;
        } catch (Exception ignored) {
            return Set.of();
        }
    }

    /** Creates a provider wired to the given credentials. */
    public static YouTubeChannelApiProvider create(YouTubeCredentials credentials,
                                                    Duration connectTimeout,
                                                    Duration readTimeout) {
        java.net.http.HttpClient httpClient = java.net.http.HttpClient.newBuilder()
                .connectTimeout(connectTimeout).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(readTimeout);
        RestClient client = RestClient.builder()
                .baseUrl(BASE_URL)
                .requestFactory(factory)
                .requestInterceptor(new CredentialsInterceptor(credentials))
                .build();
        return new YouTubeChannelApiProvider(client);
    }
}
