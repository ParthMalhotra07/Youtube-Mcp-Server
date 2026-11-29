package com.YoutubeMcp.YoutubeMcp.similarvideo;

/**
 * Estimates the quota a request will use, before any call is made (NFR-P03, NFR-P04). Costs are
 * from the YouTube Data API quota table and still need confirming against a live call.
 */
public final class QuotaEstimator {

    public static final int VIDEOS_LIST_COST = 1;
    public static final int SEARCH_LIST_COST = 100;

    private QuotaEstimator() {
    }

    /** Search for ids, then fetch the candidates in batches. */
    public static int estimateCandidateDiscovery(int maxCandidates) {
        int batches = (maxCandidates + YouTubeProvider.MAX_BATCH_SIZE - 1) / YouTubeProvider.MAX_BATCH_SIZE;
        return SEARCH_LIST_COST + batches * VIDEOS_LIST_COST;
    }

    /** The whole similar-video request: fetch the source video, then discover candidates. */
    public static int estimateSimilarVideoRequest(int maxCandidates) {
        return VIDEOS_LIST_COST + estimateCandidateDiscovery(maxCandidates);
    }
}
