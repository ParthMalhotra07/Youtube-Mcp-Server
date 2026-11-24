package com.YoutubeMcp.YoutubeMcp.similarvideo;

import java.util.List;

/**
 * Charges the quota budget before every API call and rejects the call if the budget cannot
 * cover it. Retries or caching decorators placed around this one are counted correctly, because
 * every call that reaches the API passes through here (NFR-P04).
 */
public final class QuotaTrackingProvider implements YouTubeProvider {

    private final YouTubeProvider delegate;
    private final QuotaTracker quota;

    public QuotaTrackingProvider(YouTubeProvider delegate, QuotaTracker quota) {
        this.delegate = delegate;
        this.quota = quota;
    }

    @Override
    public VideoMetadata getVideo(String videoId) {
        quota.charge(QuotaEstimator.VIDEOS_LIST_COST);
        return delegate.getVideo(videoId);
    }

    @Override
    public List<String> searchVideoIds(String query, int maxResults) {
        quota.charge(QuotaEstimator.SEARCH_LIST_COST);
        return delegate.searchVideoIds(query, maxResults);
    }

    @Override
    public List<VideoMetadata> getVideos(List<String> videoIds) {
        if (videoIds.isEmpty()) {
            return List.of();
        }
        quota.charge(QuotaEstimator.VIDEOS_LIST_COST);
        return delegate.getVideos(videoIds);
    }
}
