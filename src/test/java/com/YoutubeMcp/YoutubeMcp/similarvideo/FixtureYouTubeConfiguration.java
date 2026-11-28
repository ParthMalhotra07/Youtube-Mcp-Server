package com.YoutubeMcp.YoutubeMcp.similarvideo;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * For whole-application tests (system tests through MCP): replaces the YouTube provider with one
 * that talks to {@link FixtureYouTubeServer} instead of Google, keeping the real cache, retry and
 * quota layers and the application's own settings. Import it with
 * {@code @Import(FixtureYouTubeConfiguration.class)}; tests of other features can do the same to
 * get a working similar-video tool without a key or network.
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
}
