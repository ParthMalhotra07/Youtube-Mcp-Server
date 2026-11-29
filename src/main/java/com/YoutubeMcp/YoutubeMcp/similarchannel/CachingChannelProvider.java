package com.YoutubeMcp.YoutubeMcp.similarchannel;

import com.YoutubeMcp.YoutubeMcp.similarvideo.CacheProperties;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Ticker;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Caches recent YouTube channel responses in memory so repeated requests cost zero quota (NFR-02).
 * Sits outermost, so cache hits never reach {@link RetryingChannelProvider} or
 * {@link QuotaTrackingChannelProvider}.
 */
public final class CachingChannelProvider implements ChannelProvider {

    static final long MAX_CHANNELS = 10_000;
    static final long MAX_SEARCHES = 1_000;

    private final ChannelProvider delegate;
    private final Cache<String, ChannelMetadata> channelsById;
    private final Cache<String, ChannelMetadata> channelsByAlias;
    private final Cache<SearchKey, List<String>> searches;
    private final Cache<String, Boolean> unavailable;

    private record SearchKey(String query, int maxResults) {
    }

    public CachingChannelProvider(ChannelProvider delegate, CacheProperties properties) {
        this(delegate, properties, Ticker.systemTicker());
    }

    CachingChannelProvider(ChannelProvider delegate, CacheProperties properties, Ticker ticker) {
        this.delegate = delegate;
        this.channelsById = Caffeine.newBuilder().expireAfterWrite(properties.ttl())
                .maximumSize(MAX_CHANNELS).ticker(ticker).build();
        this.channelsByAlias = Caffeine.newBuilder().expireAfterWrite(properties.ttl())
                .maximumSize(MAX_CHANNELS).ticker(ticker).build();
        this.searches = Caffeine.newBuilder().expireAfterWrite(properties.ttl())
                .maximumSize(MAX_SEARCHES).ticker(ticker).build();
        this.unavailable = Caffeine.newBuilder().expireAfterWrite(properties.unavailableTtl())
                .maximumSize(MAX_CHANNELS).ticker(ticker).build();
    }

    @Override
    public ChannelMetadata getChannelById(String channelId) {
        if (unavailable.getIfPresent("id:" + channelId) != null) {
            throw new ChannelUnavailableException();
        }
        try {
            return channelsById.get(channelId, delegate::getChannelById);
        } catch (ChannelUnavailableException e) {
            unavailable.put("id:" + channelId, Boolean.TRUE);
            throw e;
        }
    }

    @Override
    public ChannelMetadata getChannelByHandle(String handle) {
        return getChannelByAlias("handle:" + normalizeHandle(handle), () -> delegate.getChannelByHandle(handle));
    }

    @Override
    public ChannelMetadata getChannelByUsername(String username) {
        return getChannelByAlias("username:" + username, () -> delegate.getChannelByUsername(username));
    }

    private ChannelMetadata getChannelByAlias(String key, Supplier<ChannelMetadata> resolve) {
        if (unavailable.getIfPresent(key) != null) {
            throw new ChannelUnavailableException();
        }
        try {
            ChannelMetadata found = channelsByAlias.get(key, ignored -> resolve.get());
            if (found != null && found.id() != null) {
                channelsById.put(found.id(), found);
            }
            return found;
        } catch (ChannelUnavailableException e) {
            unavailable.put(key, Boolean.TRUE);
            throw e;
        }
    }

    @Override
    public List<String> searchChannelIds(String query, int maxResults) {
        return searches.get(new SearchKey(query, maxResults),
                key -> List.copyOf(delegate.searchChannelIds(query, maxResults)));
    }

    @Override
    public List<ChannelMetadata> getChannels(List<String> channelIds) {
        Set<String> wanted = new LinkedHashSet<>(channelIds);
        Map<String, ChannelMetadata> found = new HashMap<>(channelsById.getAllPresent(wanted));

        List<String> missing = new ArrayList<>();
        for (String id : wanted) {
            if (!found.containsKey(id) && unavailable.getIfPresent("id:" + id) == null) {
                missing.add(id);
            }
        }
        if (!missing.isEmpty()) {
            for (ChannelMetadata channel : delegate.getChannels(missing)) {
                channelsById.put(channel.id(), channel);
                found.put(channel.id(), channel);
            }
            for (String id : missing) {
                if (!found.containsKey(id)) {
                    unavailable.put("id:" + id, Boolean.TRUE);
                }
            }
        }

        List<ChannelMetadata> result = new ArrayList<>();
        for (String id : wanted) {
            ChannelMetadata channel = found.get(id);
            if (channel != null) {
                result.add(channel);
            }
        }
        return result;
    }

    private static String normalizeHandle(String handle) {
        String trimmed = handle.strip().toLowerCase(Locale.ROOT);
        return trimmed.startsWith("@") ? trimmed : "@" + trimmed;
    }
}

