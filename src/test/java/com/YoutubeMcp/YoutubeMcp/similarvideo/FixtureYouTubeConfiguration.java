package com.YoutubeMcp.YoutubeMcp.similarvideo;

import com.YoutubeMcp.YoutubeMcp.similarchannel.CachingChannelProvider;
import com.YoutubeMcp.YoutubeMcp.similarchannel.ChannelProvider;
import com.YoutubeMcp.YoutubeMcp.similarchannel.QuotaTrackingChannelProvider;
import com.YoutubeMcp.YoutubeMcp.similarchannel.RetryingChannelProvider;
import com.YoutubeMcp.YoutubeMcp.similarchannel.YouTubeChannelApiProvider;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * For whole-application tests (system tests through MCP): replaces the YouTube providers with ones
 * that talk to {@link FixtureYouTubeServer} instead of Google, keeping the real cache, retry and
 * quota layers and the application's own settings. Import it with
 * {@code @Import(FixtureYouTubeConfiguration.class)}; tests of other features can do the same to
 * get working similar-video and similar-channel tools without a key or network.
 */
@TestConfiguration(proxyBeanMethods = false)
public class FixtureYouTubeConfiguration {

    @Bean
    FixtureYouTubeServer fixtureYouTubeServer() {
        return new FixtureYouTubeServer();
    }

    @Bean
    @Primary
    YouTubeProvider fixtureYouTubeProvider(FixtureYouTubeServer server, QuotaTracker quota, CacheProperties cache) {
        YouTubeProvider charged = new QuotaTrackingProvider(new YouTubeApiProvider(server.client()), quota);
        return new CachingYouTubeProvider(new RetryingYouTubeProvider(charged), cache);
    }

    @Bean
    @Primary
    ChannelProvider fixtureChannelProvider(FixtureYouTubeServer server, QuotaTracker quota, CacheProperties cache) {
        ChannelProvider charged = new QuotaTrackingChannelProvider(
                new YouTubeChannelApiProvider(server.client()), quota);
        return new CachingChannelProvider(new RetryingChannelProvider(charged), cache);
    }
}
