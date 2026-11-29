package com.YoutubeMcp.YoutubeMcp.similarchannel;

import java.util.List;

/**
 * Mockable boundary between similar-channel discovery and the YouTube Data API (SE-6).
 * All implementations make zero API calls for cache-hit paths.
 */
public interface ChannelProvider {

    /**
     * Resolves a channel by its canonical ID (cost: 1 quota unit via channels.list).
     *
     * @throws ChannelUnavailableException if the channel is not found
     * @throws ChannelApiException on YouTube API errors
     */
    ChannelMetadata getChannelById(String channelId);

    /**
     * Resolves a channel by its handle, e.g. "@SomeChannel" (cost: 1 quota unit via channels.list?forHandle=).
     *
     * @throws ChannelUnavailableException if the channel is not found
     * @throws ChannelApiException on YouTube API errors
     */
    ChannelMetadata getChannelByHandle(String handle);

    /** Resolves a legacy username through channels.list with forUsername. */
    ChannelMetadata getChannelByUsername(String username);

    /**
     * Searches for channels matching the query and returns their IDs
     * (cost: 100 quota units via search.list?type=channel).
     */
    List<String> searchChannelIds(String query, int maxResults);

    /**
     * Batch-fetches channel metadata by IDs (cost: 1 quota unit per batch call via channels.list).
     * Returns only channels that are available; unavailable ones are silently skipped.
     */
    List<ChannelMetadata> getChannels(List<String> channelIds);

    int MAX_BATCH_SIZE = 50;
}

