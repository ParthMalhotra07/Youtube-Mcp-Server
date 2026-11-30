package com.YoutubeMcp.YoutubeMcp.similarchannel;

import com.YoutubeMcp.YoutubeMcp.similarvideo.QuotaTracker;
import java.util.List;

/**
 * Charges the shared {@link QuotaTracker} before every YouTube channel API call and rejects
 * the call if the remaining budget cannot cover it. Sits inside {@link RetryingChannelProvider}
 * and {@link CachingChannelProvider} so every real attempt (including retries) is charged and
 * cache hits are free.
 */
public final class QuotaTrackingChannelProvider implements ChannelProvider {

    private final ChannelProvider delegate;
    private final QuotaTracker quota;

    public QuotaTrackingChannelProvider(ChannelProvider delegate, QuotaTracker quota) {
        this.delegate = delegate;
        this.quota = quota;
    }

    @Override
    public ChannelMetadata getChannelById(String channelId) {
        quota.charge(ChannelQuotaEstimator.CHANNELS_LIST_COST);
        return delegate.getChannelById(channelId);
    }

    @Override
    public ChannelMetadata getChannelByHandle(String handle) {
        quota.charge(ChannelQuotaEstimator.CHANNELS_LIST_COST);
        return delegate.getChannelByHandle(handle);
    }

    @Override
    public ChannelMetadata getChannelByUsername(String username) {
        quota.charge(ChannelQuotaEstimator.CHANNELS_LIST_COST);
        return delegate.getChannelByUsername(username);
    }

    @Override
    public List<String> searchChannelIds(String query, int maxResults) {
        quota.charge(ChannelQuotaEstimator.SEARCH_LIST_COST);
        return delegate.searchChannelIds(query, maxResults);
    }

    @Override
    public List<ChannelMetadata> getChannels(List<String> channelIds) {
        if (channelIds.isEmpty()) {
            return List.of();
        }
        quota.charge(ChannelQuotaEstimator.CHANNELS_LIST_COST);
        return delegate.getChannels(channelIds);
    }
}

