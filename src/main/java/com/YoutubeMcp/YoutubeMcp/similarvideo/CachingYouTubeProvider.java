package com.YoutubeMcp.YoutubeMcp.similarvideo;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Ticker;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Keeps recent YouTube answers in memory so repeated requests cost no quota and no time (NFR-P03).
 * Entries expire after a fixed time, never more than 24 hours (SRS 6.1), so cached metadata does not
 * go stale for long.
 *
 * <p>This is the outermost provider: a cache hit never reaches the retry or quota layers, so it is
 * free. Successful answers are cached. Of the failures, only "this video is unavailable" is
 * remembered, for a shorter time, so asking again for a deleted or private video costs nothing; all
 * other failures (network, rate limit, quota, key) are never cached, so the next request tries again.
 */
public final class CachingYouTubeProvider implements YouTubeProvider {

    /** How long an answer is kept by default. */
    public static final Duration DEFAULT_TTL = CacheProperties.DEFAULT_TTL;
    static final long MAX_VIDEOS = 10_000;
    static final long MAX_SEARCHES = 1_000;

    private final YouTubeProvider delegate;
    private final Cache<String, VideoMetadata> videos;
    private final Cache<SearchKey, List<String>> searches;
    private final Cache<String, Boolean> unavailable;

    private record SearchKey(String query, int maxResults) {
    }

    public CachingYouTubeProvider(YouTubeProvider delegate, CacheProperties properties) {
        this(delegate, properties, Ticker.systemTicker());
    }

    CachingYouTubeProvider(YouTubeProvider delegate, CacheProperties properties, Ticker ticker) {
        this.delegate = delegate;
        this.videos = Caffeine.newBuilder().expireAfterWrite(properties.ttl()).maximumSize(MAX_VIDEOS)
                .ticker(ticker).build();
        this.searches = Caffeine.newBuilder().expireAfterWrite(properties.ttl()).maximumSize(MAX_SEARCHES)
                .ticker(ticker).build();
        this.unavailable = Caffeine.newBuilder().expireAfterWrite(properties.unavailableTtl()).maximumSize(MAX_VIDEOS)
                .ticker(ticker).build();
    }

    @Override
    public VideoMetadata getVideo(String videoId) {
        if (unavailable.getIfPresent(videoId) != null) {
            throw new VideoUnavailableException();
        }
        try {
            return videos.get(videoId, delegate::getVideo);
        } catch (VideoUnavailableException e) {
            unavailable.put(videoId, Boolean.TRUE);
            throw e;
        }
    }

    @Override
    public List<String> searchVideoIds(String query, int maxResults) {
        return searches.get(new SearchKey(query, maxResults), key -> List.copyOf(delegate.searchVideoIds(query, maxResults)));
    }

    /**
     * Fetches only the ids that are neither cached nor known to be unavailable, in one call, and
     * returns the videos in the order they were asked for. Ids YouTube did not return are remembered
     * as unavailable and left out.
     */
    @Override
    public List<VideoMetadata> getVideos(List<String> videoIds) {
        Set<String> wanted = new LinkedHashSet<>(videoIds);
        Map<String, VideoMetadata> found = new HashMap<>(videos.getAllPresent(wanted));

        List<String> missing = new ArrayList<>();
        for (String id : wanted) {
            if (!found.containsKey(id) && unavailable.getIfPresent(id) == null) {
                missing.add(id);
            }
        }
        if (!missing.isEmpty()) {
            for (VideoMetadata video : delegate.getVideos(missing)) {
                videos.put(video.id(), video);
                found.put(video.id(), video);
            }
            for (String id : missing) {
                if (!found.containsKey(id)) {
                    unavailable.put(id, Boolean.TRUE);
                }
            }
        }

        List<VideoMetadata> result = new ArrayList<>();
        for (String id : wanted) {
            VideoMetadata video = found.get(id);
            if (video != null) {
                result.add(video);
            }
        }
        return result;
    }
}
