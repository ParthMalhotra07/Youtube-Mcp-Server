package com.YoutubeMcp.YoutubeMcp.similarvideo;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(YouTubeProperties.class)
class SimilarVideoConfiguration {

    static final String API_KEY_HEADER = "x-goog-api-key";

    /**
     * The key is sent in a header, never in the URL, so it cannot leak through logged URLs or
     * exception messages (SRS 3.4). Startup fails fast if the key is missing.
     */
    @Bean
    YouTubeProvider youTubeProvider(YouTubeProperties properties) {
        if (properties.apiKey() == null || properties.apiKey().isBlank()) {
            throw new IllegalStateException(
                    "YouTube API key is not configured. Set the YOUTUBE_API_KEY environment variable.");
        }
        RestClient client = RestClient.builder()
                .baseUrl(YouTubeApiProvider.BASE_URL)
                .defaultHeader(API_KEY_HEADER, properties.apiKey())
                .build();
        return new YouTubeApiProvider(client);
    }
}
