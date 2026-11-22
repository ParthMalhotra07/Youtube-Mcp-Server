package com.YoutubeMcp.YoutubeMcp.similarvideo;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(YouTubeProperties.class)
class SimilarVideoConfiguration {

    @Bean
    YouTubeProvider youTubeProvider() {
        return new YouTubeApiProvider(RestClient.builder().baseUrl(YouTubeApiProvider.BASE_URL).build());
    }
}
