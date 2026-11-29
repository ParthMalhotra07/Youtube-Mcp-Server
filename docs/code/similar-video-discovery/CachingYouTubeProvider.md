# CachingYouTubeProvider

Source: [`CachingYouTubeProvider.java`](../../../src/main/java/com/YoutubeMcp/YoutubeMcp/similarvideo/CachingYouTubeProvider.java)  
Kind: class  
Requirements: NFR-P03

## What it does

Keeps recent YouTube answers in memory so repeated requests cost no quota and no time (NFR-P03). Entries expire after a fixed time, never more than 24 hours (SRS 6.1), so cached metadata does not go stale for long.

This is the outermost provider: a cache hit never reaches the retry or quota layers, so it is free. Successful answers are cached. Of the failures, only "this video is unavailable" is remembered, for a shorter time, so asking again for a deleted or private video costs nothing; all other failures (network, rate limit, quota, key) are never cached, so the next request tries again.

## Members

- `public static final Duration DEFAULT_TTL`: How long an answer is kept by default.
- `public List<VideoMetadata> getVideos(List<String> videoIds)`: Fetches only the ids that are neither cached nor known to be unavailable, in one call, and returns the videos in the order they were asked for.
