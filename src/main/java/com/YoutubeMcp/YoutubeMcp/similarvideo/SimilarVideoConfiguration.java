package com.YoutubeMcp.YoutubeMcp.similarvideo;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(YouTubeProperties.class)
class SimilarVideoConfiguration {
}
