package com.YoutubeMcp.YoutubeMcp.recommendation;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import tools.jackson.databind.JsonNode;

/** Bounded, read-only official API implementation of FR-07. No account cache is retained. */
public final class YoutubeAccountReader implements RecommendationProvider {
    private static final String VIDEO_FIELDS = "items(id,snippet(title,description,tags,categoryId,channelId,channelTitle,defaultAudioLanguage),contentDetails(duration))";
    private final YoutubeApi api;
    private final YoutubeTokenSource tokens;
    private final DailyQuotaBudget budget;
    private final RecommendationCandidateCache candidateCache = new RecommendationCandidateCache();

    public YoutubeAccountReader(YoutubeApi api, YoutubeTokenSource tokens, DailyQuotaBudget budget) {
        this.api = api;
        this.tokens = tokens;
        this.budget = budget;
    }

    /** Clear cached public candidates when the connected account disconnects. */
    public void clearCandidateCache() {
        candidateCache.clear();
    }

    /** Reserve all source reads together before the first API call (max 9 units by default). */
    public AccountSources readAll(RecommendationRequest request) {
        return execute(4 * request.maxPagesPerEndpoint() + 1, session -> new AccountSources(
                session.likes(request), session.channels(request), session.playlists(request)));
    }

    public RecommendationResponse recommend(RecommendationRequest request, String topic) {
        return recommend(request, topic, Set.of());
    }

    public RecommendationResponse recommend(RecommendationRequest request, String topic,
                                            Set<String> excludedVideoIds) {
        var exclusions = excludedVideoIds == null ? Set.<String>of() : Set.copyOf(excludedVideoIds);
        String requestedTopic = topic == null || topic.isBlank() ? null : topic.trim();
        if (requestedTopic != null && InterestText.tokens(requestedTopic).isEmpty()) {
            throw new IllegalArgumentException("topic must contain searchable terms");
        }
        // search.list costs 100 units per call; reserve the worst case before any account or candidate reads.
        int searchPages = request.maxPagesPerEndpoint();
        int sourceUnits = 4 * request.maxPagesPerEndpoint() + 1;
        int candidateUnits = searchPages * 100 + 1;
        return execute(sourceUnits + candidateUnits, session -> {
            var account = new AccountSources(session.likes(request), session.channels(request), session.playlists(request));
            var profile = new InterestProfileBuilder().build(account, requestedTopic);
            if (profile.terms().isEmpty()) {
                throw new RecommendationException(RecommendationException.Code.NO_SEARCH_TERMS);
            }
            var candidates = session.candidates(profile, requestedTopic, request);
            var recommendations = new RecommendationRanker().rank(profile, account, candidates,
                    request.maxResults(), requestedTopic, exclusions);
            String notice = recommendations.isEmpty()
                    ? candidates.isEmpty() ? requestedTopic == null
                            ? "No searchable candidates matched the available profile signals."
                            : "No YouTube candidates were found for the supplied topic."
                    : requestedTopic != null
                            ? "No candidates matched the supplied topic and account profile. Try a different topic."
                    : "No new recommendations remained after exclusions. Try fewer excluded IDs or a different topic."
                    : null;
            var disclosures = new ArrayList<>(profile.disclosures());
            if (requestedTopic != null) {
                disclosures.add(profile.personalised()
                        ? "The supplied topic constrained candidate discovery; authorised account signals personalized ranking within that topic."
                        : "The supplied topic constrained candidate discovery; suggestions are non-personalised because no usable account signals were available.");
            }
            return new RecommendationResponse(recommendations, profile.personalised(), disclosures,
                    candidates.size(), notice);
        });
    }

    @Override
    public SourceData<VideoMetadata> likedVideos(RecommendationRequest request) {
        return execute(request.maxPagesPerEndpoint(), session -> session.likes(request));
    }

    @Override
    public SourceData<ChannelMetadata> subscriptions(RecommendationRequest request) {
        return execute(request.maxPagesPerEndpoint(), session -> session.channels(request));
    }

    @Override
    public SourceData<VideoMetadata> playlistVideos(RecommendationRequest request) {
        return execute(2 * request.maxPagesPerEndpoint() + 1, session -> session.playlists(request));
    }

    private <T> T execute(int estimatedUnits, Function<ReadSession, T> operation) {
        String token = tokens.accessToken(); // No identity or token is accepted from the caller.
        var reservation = budget.reserve(estimatedUnits);
        return operation.apply(new ReadSession(token, reservation));
    }

    private final class ReadSession {
        private final String token;
        private final DailyQuotaBudget.Reservation reservation;

        private ReadSession(String token, DailyQuotaBudget.Reservation reservation) {
            this.token = token;
            this.reservation = reservation;
        }

        private JsonNode get(String endpoint, Map<String, String> parameters) {
            reservation.beforeCall();
            return api.get(endpoint, parameters, token);
        }

        private SourceData<VideoMetadata> likes(RecommendationRequest request) {
            try {
                var page = pages("videos", Map.of("part", "snippet,contentDetails", "myRating", "like",
                        "fields", "nextPageToken," + VIDEO_FIELDS), request.candidateLimit(), request.maxPagesPerEndpoint());
                return videos(page.items(), page.partial());
            } catch (RecommendationException failure) {
                return inaccessibleOrThrow(failure);
            }
        }

        private SourceData<ChannelMetadata> channels(RecommendationRequest request) {
            try {
                var page = pages("subscriptions", Map.of("part", "snippet", "mine", "true",
                        "fields", "nextPageToken,items(snippet(title,description,resourceId/channelId))"),
                        request.candidateLimit(), request.maxPagesPerEndpoint());
                var channels = new LinkedHashMap<String, ChannelMetadata>();
                boolean partial = page.partial();
                for (var item : page.items()) {
                    var snippet = item.path("snippet");
                    String id = text(snippet.path("resourceId"), "channelId");
                    if (id == null || id.isBlank()) { partial = true; continue; }
                    channels.putIfAbsent(id, new ChannelMetadata(id, text(snippet, "title"), text(snippet, "description")));
                }
                return source(new ArrayList<>(channels.values()), partial);
            } catch (RecommendationException failure) {
                return inaccessibleOrThrow(failure);
            }
        }

        private SourceData<VideoMetadata> playlists(RecommendationRequest request) {
            Page playlists;
            try {
                playlists = pages("playlists", Map.of("part", "id", "mine", "true", "fields", "nextPageToken,items(id)"),
                        request.candidateLimit(), request.maxPagesPerEndpoint());
            } catch (RecommendationException failure) {
                return inaccessibleOrThrow(failure);
            }
            boolean partial = playlists.partial();
            var ids = new LinkedHashSet<String>();
            int itemPages = 0;
            for (var playlist : playlists.items()) {
                if (itemPages == request.maxPagesPerEndpoint() || ids.size() == request.candidateLimit()) {
                    partial = true;
                    break;
                }
                String playlistId = text(playlist, "id");
                if (playlistId == null || playlistId.isBlank()) { partial = true; continue; }
                String next = null;
                do {
                    var params = new LinkedHashMap<>(Map.of("part", "contentDetails", "playlistId", playlistId,
                            "fields", "nextPageToken,items(contentDetails/videoId)",
                            "maxResults", Integer.toString(request.candidateLimit() - ids.size())));
                    if (next != null) params.put("pageToken", next);
                    JsonNode response;
                    itemPages++;
                    try {
                        response = get("playlistItems", params);
                    } catch (RecommendationException failure) {
                        if (failure.code() != RecommendationException.Code.SOURCE_INACCESSIBLE) throw failure;
                        partial = true;
                        break;
                    }
                    for (var item : items(response)) {
                        String id = text(item.path("contentDetails"), "videoId");
                        if (!validVideoId(id)) { partial = true; continue; }
                        if (ids.size() < request.candidateLimit()) ids.add(id);
                        else partial = true;
                    }
                    next = text(response, "nextPageToken");
                    if (next != null && (itemPages == request.maxPagesPerEndpoint() || ids.size() == request.candidateLimit())) {
                        partial = true;
                        break;
                    }
                } while (next != null);
            }
            if (ids.isEmpty()) return source(List.of(), partial);
            try {
                var response = get("videos", Map.of("part", "snippet,contentDetails", "id", String.join(",", ids), "fields", VIDEO_FIELDS));
                var result = videos(items(response), partial);
                // Deleted/private videos may be omitted silently by videos.list.
                var requested = result.items().stream().filter(video -> ids.contains(video.videoId())).toList();
                return source(requested, result.status() == SourceData.Status.PARTIAL || requested.size() != ids.size());
            } catch (RecommendationException failure) {
                if (failure.code() != RecommendationException.Code.SOURCE_INACCESSIBLE) throw failure;
                return source(List.of(), true);
            }
        }

        private List<VideoMetadata> candidates(InterestProfile profile, String topic, RecommendationRequest request) {
            var query = topic != null ? topic : profile.terms().entrySet().stream()
                    .sorted(Map.Entry.<String, Double>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                    .limit(3).map(Map.Entry::getKey).collect(java.util.stream.Collectors.joining(" "));
            var cached = candidateCache.find(query);
            if (cached.isPresent()) return cached.get();
            var ids = new LinkedHashSet<String>();
            String next = null;
            boolean partial = false;
            for (int page = 0; page < request.maxPagesPerEndpoint(); page++) {
                var params = new LinkedHashMap<String, String>();
                params.put("part", "snippet");
                params.put("type", "video");
                params.put("q", query);
                params.put("maxResults", Integer.toString(request.candidateLimit() - ids.size()));
                params.put("fields", "nextPageToken,items(id/videoId)");
                if (next != null) params.put("pageToken", next);
                var response = get("search", params);
                for (var item : items(response)) {
                    String id = text(item.path("id"), "videoId");
                    if (!validVideoId(id)) { partial = true; continue; }
                    ids.add(id);
                    if (ids.size() >= request.candidateLimit()) break;
                }
                next = text(response, "nextPageToken");
                if (next == null || ids.size() >= request.candidateLimit()) break;
                if (page + 1 == request.maxPagesPerEndpoint()) partial = true;
            }
            if (ids.isEmpty()) {
                candidateCache.put(query, List.of());
                return List.of();
            }
            var fields = VIDEO_FIELDS;
            var response = get("videos", Map.of("part", "snippet,contentDetails", "id", String.join(",", ids), "fields", fields));
            var parsed = videos(items(response), partial);
            if (parsed.items().size() != ids.size()) partial = true;
            candidateCache.put(query, parsed.items());
            return parsed.items();
        }

        private Page pages(String endpoint, Map<String, String> base, int limit, int maxPages) {
            var result = new ArrayList<JsonNode>();
            String next = null;
            for (int page = 0; page < maxPages; page++) {
                var parameters = new LinkedHashMap<>(base);
                parameters.put("maxResults", Integer.toString(limit - result.size()));
                if (next != null) parameters.put("pageToken", next);
                JsonNode response;
                try {
                    response = get(endpoint, parameters);
                } catch (RecommendationException failure) {
                    if (failure.code() == RecommendationException.Code.SOURCE_INACCESSIBLE && !result.isEmpty()) {
                        return new Page(result, true);
                    }
                    throw failure;
                }
                boolean overflow = false;
                for (var item : items(response)) {
                    if (result.size() < limit) result.add(item);
                    else overflow = true;
                }
                next = text(response, "nextPageToken");
                if (overflow || next == null || result.size() == limit) return new Page(result, overflow || next != null);
            }
            return new Page(result, next != null);
        }
    }

    private record Page(List<JsonNode> items, boolean partial) { }

    private static JsonNode items(JsonNode response) {
        if (response == null || !response.path("items").isArray()) {
            throw new RecommendationException(RecommendationException.Code.INVALID_RESPONSE);
        }
        return response.path("items");
    }

    private static String text(JsonNode node, String key) {
        var value = node.path(key);
        return value.isString() ? value.asString() : null;
    }

    private static boolean validVideoId(String id) {
        return id != null && id.matches("[A-Za-z0-9_-]{11}");
    }

    private static SourceData<VideoMetadata> videos(Iterable<JsonNode> items, boolean partial) {
        var videos = new LinkedHashMap<String, VideoMetadata>();
        for (var item : items) {
            String id = text(item, "id");
            if (!validVideoId(id)) { partial = true; continue; }
            var snippet = item.path("snippet");
            List<String> tags = null;
            if (snippet.path("tags").isArray()) {
                tags = new ArrayList<>();
                for (var tag : snippet.path("tags")) { if (tag.isString()) tags.add(tag.asString()); }
            }
            Long seconds = null;
            String duration = text(item.path("contentDetails"), "duration");
            if (duration != null) {
                try {
                    long parsed = Duration.parse(duration).getSeconds();
                    if (parsed >= 0) seconds = parsed;
                } catch (RuntimeException ignored) { /* Unknown duration stays unknown. */ }
            }
            String language = text(snippet, "defaultAudioLanguage");
            videos.putIfAbsent(id, new VideoMetadata(id, text(snippet, "title"), text(snippet, "description"), tags,
                    text(snippet, "categoryId"), text(snippet, "channelId"), text(snippet, "channelTitle"), seconds, language));
        }
        return source(new ArrayList<>(videos.values()), partial);
    }

    private static <T> SourceData<T> source(List<T> values, boolean partial) {
        return new SourceData<>(partial ? SourceData.Status.PARTIAL : values.isEmpty() ? SourceData.Status.EMPTY : SourceData.Status.AVAILABLE, values);
    }

    private static <T> SourceData<T> inaccessibleOrThrow(RecommendationException failure) {
        if (failure.code() != RecommendationException.Code.SOURCE_INACCESSIBLE) throw failure;
        return new SourceData<>(SourceData.Status.INACCESSIBLE, List.of());
    }
}
