package com.YoutubeMcp.YoutubeMcp.similarchannel;

/**
 * Quota costs for the similar-channel workflow.
 * Costs are from the YouTube Data API quota table (channels.list = 1, search.list = 100).
 */
public final class ChannelQuotaEstimator {

    public static final int CHANNELS_LIST_COST = 1;   // channels.list (resolve seed or batch fetch)
    public static final int SEARCH_LIST_COST = 100;   // search.list type=channel

    private ChannelQuotaEstimator() {}

    /** Search for channel IDs, then fetch the candidates in batches of 50. */
    public static int estimateCandidateDiscovery(int maxCandidates) {
        int batches = (maxCandidates + ChannelProvider.MAX_BATCH_SIZE - 1) / ChannelProvider.MAX_BATCH_SIZE;
        return SEARCH_LIST_COST + batches * CHANNELS_LIST_COST;
    }

    /** Full similar-channel workflow: resolve seed + discover candidates. */
    public static int estimateSimilarChannelRequest(int maxCandidates) {
        return CHANNELS_LIST_COST + estimateCandidateDiscovery(maxCandidates);
    }
}

