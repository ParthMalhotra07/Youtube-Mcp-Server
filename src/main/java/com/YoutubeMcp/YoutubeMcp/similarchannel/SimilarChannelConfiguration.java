package com.YoutubeMcp.YoutubeMcp.similarchannel;

import com.YoutubeMcp.YoutubeMcp.similarvideo.CacheProperties;
import com.YoutubeMcp.YoutubeMcp.similarvideo.QuotaTracker;
import com.YoutubeMcp.YoutubeMcp.similarvideo.YouTubeCredentials;
import com.YoutubeMcp.YoutubeMcp.similarvideo.YouTubeProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Spring configuration for the similar-channels feature (FR-2).
 *
 * <p>Shares {@link QuotaTracker}, {@link YouTubeCredentials}, and {@link CacheProperties} with
 * similar-video discovery and the unified quota ledger (NFR-03, TQ-6).
 * Provider layers, outermost first: cache (a hit is free), retry (429/5xx only), quota tracker
 * (charges every real API attempt, including retries), then the real YouTube API client.
 */
@Configuration(proxyBeanMethods = false)
public class SimilarChannelConfiguration {

    @Bean
    ChannelProvider channelProvider(YouTubeCredentials credentials, YouTubeProperties properties,
                                    QuotaTracker quota, CacheProperties cache) {
        ChannelProvider api = YouTubeChannelApiProvider.create(
                credentials, properties.connectTimeout(), properties.readTimeout());
        ChannelProvider charged = new QuotaTrackingChannelProvider(api, quota);
        return new CachingChannelProvider(new RetryingChannelProvider(charged), cache);
    }
}
