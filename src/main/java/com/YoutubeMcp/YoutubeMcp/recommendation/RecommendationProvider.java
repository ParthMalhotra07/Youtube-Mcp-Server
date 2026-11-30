package com.YoutubeMcp.YoutubeMcp.recommendation;

/**
 * Mockable boundary for official YouTube API reads (NFR-07).
 * Implementations must be scoped to the current authenticated account and verify
 * OAuth consent before any account read. Account identity must come from the
 * authentication layer, never from an MCP argument. No credentials belong in these models.
 *
 * Each source read must honour the request limits. Use PARTIAL when pagination
 * caps or unavailable items prevent complete coverage. Fatal authentication,
 * quota and network failures must not be converted into EMPTY results.
 * Upfront workflow quota reservation belongs in the service before these calls.
 */
public interface RecommendationProvider {
    SourceData<VideoMetadata> likedVideos(RecommendationRequest request);

    SourceData<ChannelMetadata> subscriptions(RecommendationRequest request);

    /** Read video metadata from the authorised user's playlists. */
    SourceData<VideoMetadata> playlistVideos(RecommendationRequest request);
}
