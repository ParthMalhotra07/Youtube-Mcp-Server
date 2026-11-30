package com.YoutubeMcp.YoutubeMcp.recommendation;

import com.YoutubeMcp.YoutubeMcp.WorkflowLimits;
import com.YoutubeMcp.YoutubeMcp.engagement.EngagementAnalyzer;
import com.YoutubeMcp.YoutubeMcp.engagement.EngagementReport;
import com.YoutubeMcp.YoutubeMcp.engagement.EngagementTrends.Period;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeParseException;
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
    private static final String VIDEO_FIELDS = "items(id,snippet(title,description,tags,categoryId,channelId,channelTitle,defaultAudioLanguage,publishedAt),contentDetails(duration))";
    private final YoutubeApi api;
    private final YoutubeTokenSource tokens;
    private final DailyQuotaBudget budget;
    private final WorkflowLimits limits;
    private final RecommendationCandidateCache candidateCache = new RecommendationCandidateCache();

    public YoutubeAccountReader(YoutubeApi api, YoutubeTokenSource tokens, DailyQuotaBudget budget) {
        this(api, tokens, budget, WorkflowLimits.DEFAULT);
    }

    public YoutubeAccountReader(YoutubeApi api, YoutubeTokenSource tokens, DailyQuotaBudget budget,
                                WorkflowLimits limits) {
        this.api = api;
        this.tokens = tokens;
        this.budget = budget;
        this.limits = limits;
    }

    private RecommendationRequest bounded(RecommendationRequest request) {
        int candidates = Math.min(request.candidateLimit(), limits.maxCandidates());
        return new RecommendationRequest(Math.min(request.maxResults(), candidates), candidates,
                Math.min(request.maxPagesPerEndpoint(), limits.maxPages()));
    }

    /** Clear cached public candidates when the connected account disconnects. */
    public void clearCandidateCache() {
        candidateCache.clear();
    }

    /** Reserve all source reads together before the first API call (max 9 units by default). */
    public AccountSources readAll(RecommendationRequest requestedLimits) {
        var request = bounded(requestedLimits);
        return execute(4 * request.maxPagesPerEndpoint() + 1, session -> new AccountSources(
                session.likes(request), session.channels(request), session.playlists(request)));
    }

    public AccountEngagement engagement(Period earlier, Period later) {
        if (!earlier.endInclusive().isBefore(later.startInclusive())) {
            throw new IllegalArgumentException("The comparison periods must be in order and cannot overlap");
        }
        var request = bounded(RecommendationRequest.defaults());
        return execute(4 * request.maxPagesPerEndpoint() + 2, session -> {
            var likes = session.likes(request);
            var playlists = session.playlistData(request, true);
            var subscriptions = session.channels(request);
            var metadata = new LinkedHashMap<String, VideoMetadata>();
            playlists.videos().items().forEach(video -> metadata.put(video.videoId(), video));
            var report = EngagementReport.analyze(
                    new EngagementReport.Source(coverage(likes.status()), likes.items().stream()
                            .map(video -> engagementVideo(video.videoId(), video, null)).toList()),
                    new EngagementReport.Source(coverage(playlists.videos().status()), playlists.entries().stream()
                            .map(item -> engagementVideo(item.videoId(), metadata.get(item.videoId()), item.addedAt()))
                            .toList()), earlier, later);
            var channelTitles = new LinkedHashMap<String, String>();
            for (var source : List.of(likes, playlists.videos())) {
                for (var video : source.items()) {
                    if (video.channelId() != null && video.channelTitle() != null && !video.channelTitle().isBlank()) {
                        channelTitles.putIfAbsent(video.channelId(), video.channelTitle());
                    }
                }
            }
            var categoryIds = report.summary().categories().stream().map(EngagementAnalyzer.Count::id)
                    .filter(id -> id.matches("[0-9]+")).toList();
            return new AccountEngagement(report, Map.copyOf(channelTitles), session.categoryTitles(categoryIds),
                    subscriptions.status(), subscriptions.items().stream()
                            .map(channel -> new Subscription(channel.channelId(), channel.title())).toList());
        });
    }

    public List<VideoMetadata> playlistCandidates(String topic, List<String> candidateIds, String token,
                                                   DailyQuotaBudget.WorkflowReservation reservation) {
        var session = new ReadSession(token, reservation);
        return candidateIds.isEmpty()
                ? session.searchCandidates(topic, bounded(RecommendationRequest.defaults()))
                : session.loadCandidates(candidateIds, false);
    }

    private static EngagementReport.VideoRecord engagementVideo(String id, VideoMetadata video, Instant addedAt) {
        var metadata = video == null ? new EngagementAnalyzer.Video(null, null, null)
                : new EngagementAnalyzer.Video(video.channelId(), video.categoryId(), video.durationSeconds());
        return new EngagementReport.VideoRecord(id, metadata, video == null ? null : video.publishedAt(), addedAt);
    }

    private static EngagementReport.Coverage coverage(SourceData.Status status) {
        return EngagementReport.Coverage.valueOf(status.name());
    }

    public record AccountEngagement(EngagementReport report, Map<String, String> channelTitles,
                                    Map<String, String> categoryTitles, SourceData.Status subscriptionsCoverage,
                                    List<Subscription> subscriptions) { }

    public record Subscription(String channelId, String title) { }

    public RecommendationResponse recommend(RecommendationRequest request, String topic) {
        return recommend(request, topic, Set.of());
    }

    public RecommendationResponse recommend(RecommendationRequest requestedLimits, String topic,
                                            Set<String> excludedVideoIds) {
        var request = bounded(requestedLimits);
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
    public SourceData<VideoMetadata> likedVideos(RecommendationRequest requestedLimits) {
        var request = bounded(requestedLimits);
        return execute(request.maxPagesPerEndpoint(), session -> session.likes(request));
    }

    @Override
    public SourceData<ChannelMetadata> subscriptions(RecommendationRequest requestedLimits) {
        var request = bounded(requestedLimits);
        return execute(request.maxPagesPerEndpoint(), session -> session.channels(request));
    }

    @Override
    public SourceData<VideoMetadata> playlistVideos(RecommendationRequest requestedLimits) {
        var request = bounded(requestedLimits);
        return execute(2 * request.maxPagesPerEndpoint() + 1, session -> session.playlists(request));
    }

    private <T> T execute(int estimatedUnits, Function<ReadSession, T> operation) {
        String token = tokens.accessToken(); // No identity or token is accepted from the caller.
        try (var reservation = budget.reserveWorkflow(estimatedUnits)) {
            return operation.apply(new ReadSession(token, reservation));
        }
    }

    private final class ReadSession {
        private final String token;
        private final DailyQuotaBudget.WorkflowReservation reservation;

        private ReadSession(String token, DailyQuotaBudget.WorkflowReservation reservation) {
            this.token = token;
            this.reservation = reservation;
        }

        private JsonNode get(String endpoint, Map<String, String> parameters) {
            reservation.consume("search".equals(endpoint) ? 100 : 1);
            return api.get(endpoint, parameters, token);
        }

        private Map<String, String> categoryTitles(List<String> ids) {
            if (ids.isEmpty()) return Map.of();
            var titles = new LinkedHashMap<String, String>();
            try {
                for (var item : items(get("videoCategories", Map.of("part", "snippet",
                        "id", String.join(",", ids), "fields", "items(id,snippet/title)")))) {
                    String id = text(item, "id");
                    String title = text(item.path("snippet"), "title");
                    if (id != null && ids.contains(id) && title != null && !title.isBlank()) {
                        titles.putIfAbsent(id, title);
                    }
                }
            } catch (RecommendationException failure) {
                if (failure.code() != RecommendationException.Code.SOURCE_INACCESSIBLE) throw failure;
                // Category IDs are still reported if YouTube has no label for this category set.
            }
            return Map.copyOf(titles);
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
            return playlistData(request, false).videos();
        }

        private PlaylistData playlistData(RecommendationRequest request, boolean keepEntries) {
            Page playlists;
            try {
                playlists = pages("playlists", Map.of("part", "id", "mine", "true", "fields", "nextPageToken,items(id)"),
                        request.candidateLimit(), request.maxPagesPerEndpoint());
            } catch (RecommendationException failure) {
                return new PlaylistData(inaccessibleOrThrow(failure), List.of());
            }
            boolean partial = playlists.partial();
            var ids = new LinkedHashSet<String>();
            var entries = new ArrayList<PlaylistEntry>();
            int itemPages = 0;
            for (var playlist : playlists.items()) {
                if (itemPages == request.maxPagesPerEndpoint() || (keepEntries ? entries.size() : ids.size()) == request.candidateLimit()) {
                    partial = true;
                    break;
                }
                String playlistId = text(playlist, "id");
                if (playlistId == null || playlistId.isBlank()) { partial = true; continue; }
                String next = null;
                do {
                    int remaining = request.candidateLimit() - (keepEntries ? entries.size() : ids.size());
                    var params = new LinkedHashMap<>(Map.of("part", keepEntries ? "contentDetails,snippet" : "contentDetails",
                            "playlistId", playlistId, "fields", keepEntries
                                    ? "nextPageToken,items(contentDetails/videoId,snippet/publishedAt)"
                                    : "nextPageToken,items(contentDetails/videoId)", "maxResults", Integer.toString(remaining)));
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
                        if ((keepEntries ? entries.size() : ids.size()) < request.candidateLimit()) {
                            if (keepEntries) {
                                entries.add(new PlaylistEntry(id, instant(text(item.path("snippet"), "publishedAt"))));
                            }
                            ids.add(id);
                        } else {
                            partial = true;
                        }
                    }
                    next = text(response, "nextPageToken");
                    if (next != null && (itemPages == request.maxPagesPerEndpoint() || (keepEntries ? entries.size() : ids.size()) == request.candidateLimit())) {
                        partial = true;
                        break;
                    }
                } while (next != null);
            }
            if (ids.isEmpty()) return new PlaylistData(source(List.of(), partial), entries);
            try {
                var response = get("videos", Map.of("part", "snippet,contentDetails", "id", String.join(",", ids), "fields", VIDEO_FIELDS));
                var result = videos(items(response), partial);
                // Deleted/private videos may be omitted silently by videos.list.
                var requested = result.items().stream().filter(video -> ids.contains(video.videoId())).toList();
                return new PlaylistData(source(requested, result.status() == SourceData.Status.PARTIAL
                        || requested.size() != ids.size()), entries);
            } catch (RecommendationException failure) {
                if (failure.code() != RecommendationException.Code.SOURCE_INACCESSIBLE) throw failure;
                return new PlaylistData(source(List.of(), true), entries);
            }
        }

        private List<VideoMetadata> candidates(InterestProfile profile, String topic, RecommendationRequest request) {
            var query = topic != null ? topic : profile.terms().entrySet().stream()
                    .sorted(Map.Entry.<String, Double>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
                    .limit(3).map(Map.Entry::getKey).collect(java.util.stream.Collectors.joining(" "));
            String cacheKey = request.candidateLimit() + ":" + request.maxPagesPerEndpoint() + ":" + query;
            var cached = candidateCache.find(cacheKey);
            if (cached.isPresent()) return cached.get();
            var candidates = searchCandidates(query, request);
            candidateCache.put(cacheKey, candidates);
            return candidates;
        }

        private List<VideoMetadata> searchCandidates(String query, RecommendationRequest request) {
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
            return loadCandidates(List.copyOf(ids), partial);
        }

        private List<VideoMetadata> loadCandidates(List<String> ids, boolean partial) {
            if (ids.isEmpty()) return List.of();
            var response = get("videos", Map.of("part", "snippet,contentDetails", "id", String.join(",", ids),
                    "fields", VIDEO_FIELDS));
            var metadata = new LinkedHashMap<String, VideoMetadata>();
            videos(items(response), partial).items().forEach(video -> metadata.put(video.videoId(), video));
            return ids.stream().map(metadata::get).filter(java.util.Objects::nonNull).toList();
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

    private record PlaylistData(SourceData<VideoMetadata> videos, List<PlaylistEntry> entries) { }

    private record PlaylistEntry(String videoId, Instant addedAt) { }

    private static Instant instant(String value) {
        if (value == null) return null;
        try {
            return Instant.parse(value);
        } catch (DateTimeParseException invalid) {
            return null;
        }
    }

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
                    text(snippet, "categoryId"), text(snippet, "channelId"), text(snippet, "channelTitle"), seconds, language, instant(text(snippet, "publishedAt"))));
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
