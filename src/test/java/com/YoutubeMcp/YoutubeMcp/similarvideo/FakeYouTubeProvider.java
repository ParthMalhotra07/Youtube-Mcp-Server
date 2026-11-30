package com.YoutubeMcp.YoutubeMcp.similarvideo;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.core.io.ClassPathResource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * An in-memory {@link YouTubeProvider} for tests: no HTTP, no credentials, no network (TQ-5).
 *
 * <p>{@link #fromFixtures()} loads the same recorded-style fixtures the HTTP tests use
 * ({@code videos_ok}, {@code videos_batch} and {@code search_ok}), maps them the way the real
 * provider does, and passes every video through {@link MetadataSanitizer}, so the data the service
 * sees matches what it would see from {@link YouTubeApiProvider}. Videos and search results can also
 * be set by hand.
 *
 * <p>It follows the provider contract: an unknown id in {@link #getVideo} is
 * {@link VideoUnavailableException}, unknown ids in {@link #getVideos} are left out, and a batch of
 * more than {@link YouTubeProvider#MAX_BATCH_SIZE} ids is rejected. Every search query is recorded so
 * a test can check what was searched for.
 */
public final class FakeYouTubeProvider implements YouTubeProvider {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final Map<String, VideoMetadata> videos = new LinkedHashMap<>();
    private final List<String> searchResult = new ArrayList<>();
    private final List<String> searchQueries = new ArrayList<>();
    private int videoCalls;
    private int batchCalls;
    private YouTubeApiException failure;

    /** An empty provider: every video is unavailable and every search finds nothing. */
    public FakeYouTubeProvider() {
    }

    /** A provider holding the fixture videos and the fixture search result. */
    public static FakeYouTubeProvider fromFixtures() {
        FakeYouTubeProvider fake = new FakeYouTubeProvider();
        for (String name : List.of("videos_ok", "videos_batch")) {
            for (JsonNode item : read(name).get("items")) {
                MetadataSanitizer.sanitize(toMetadata(item)).ifPresent(fake::add);
            }
        }
        for (JsonNode item : read("search_ok").get("items")) {
            JsonNode videoId = item.path("id").path("videoId");
            if (videoId.isString()) {
                fake.searchResult.add(videoId.asString());
            }
        }
        return fake;
    }

    /** Adds or replaces a video. */
    public FakeYouTubeProvider add(VideoMetadata video) {
        videos.put(video.id(), video);
        return this;
    }

    /** Sets the ids every search returns, in order. */
    public FakeYouTubeProvider searchReturns(List<String> ids) {
        searchResult.clear();
        searchResult.addAll(ids);
        return this;
    }

    /** Makes every later call fail with this error, as the API would on an outage or quota error. */
    public FakeYouTubeProvider failWith(YouTubeApiException error) {
        this.failure = error;
        return this;
    }

    @Override
    public VideoMetadata getVideo(String videoId) {
        videoCalls++;
        throwIfFailing();
        VideoMetadata video = videos.get(videoId);
        if (video == null) {
            throw new VideoUnavailableException();
        }
        return video;
    }

    @Override
    public List<String> searchVideoIds(String query, int maxResults) {
        searchQueries.add(query);
        throwIfFailing();
        return List.copyOf(searchResult.subList(0, Math.min(Math.max(maxResults, 0), searchResult.size())));
    }

    @Override
    public List<VideoMetadata> getVideos(List<String> videoIds) {
        batchCalls++;
        throwIfFailing();
        if (videoIds.size() > MAX_BATCH_SIZE) {
            throw new IllegalArgumentException("At most " + MAX_BATCH_SIZE + " ids per batch");
        }
        List<VideoMetadata> found = new ArrayList<>();
        for (String id : videoIds) {
            VideoMetadata video = videos.get(id);
            if (video != null) {
                found.add(video);
            }
        }
        return found;
    }

    /** Every search query received, in order. */
    public List<String> searchQueries() {
        return List.copyOf(searchQueries);
    }

    public int videoCalls() {
        return videoCalls;
    }

    public int batchCalls() {
        return batchCalls;
    }

    private void throwIfFailing() {
        if (failure != null) {
            throw failure;
        }
    }

    private static VideoMetadata toMetadata(JsonNode item) {
        JsonNode snippet = item.path("snippet");
        List<String> tags = new ArrayList<>();
        for (JsonNode tag : snippet.path("tags")) {
            tags.add(tag.asString());
        }
        String published = text(snippet, "publishedAt");
        Duration duration = DurationParser.parse(text(item.path("contentDetails"), "duration")).orElse(null);
        return new VideoMetadata(
                text(item, "id"),
                text(snippet, "title"),
                text(snippet, "description"),
                tags,
                text(snippet, "categoryId"),
                text(snippet, "channelId"),
                text(snippet, "channelTitle"),
                published == null ? null : Instant.parse(published),
                duration,
                text(snippet, "defaultLanguage"));
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.path(field);
        return value.isString() ? value.asString() : null;
    }

    private static JsonNode read(String fixture) {
        try {
            return JSON.readTree(new ClassPathResource("fixtures/" + fixture + ".json")
                    .getContentAsString(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
