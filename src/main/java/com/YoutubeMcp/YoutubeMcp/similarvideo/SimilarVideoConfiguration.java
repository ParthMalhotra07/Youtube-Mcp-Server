package com.YoutubeMcp.YoutubeMcp.similarvideo;

import com.YoutubeMcp.YoutubeMcp.recommendation.DailyQuotaBudget;
import java.net.http.HttpClient;
import java.time.Clock;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * Spring wiring for similar-video discovery: binds the {@code youtube.*} settings and builds the
 * scorer, the credentials, the quota tracker and the layered YouTube provider.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties({YouTubeProperties.class, QuotaProperties.class, SimilarityProperties.class,
        CacheProperties.class})
class SimilarVideoConfiguration {

    /** Scorer with the configured weights; invalid weights have already stopped startup. */
    @Bean
    SimilarityScorer similarityScorer(SimilarityProperties properties) {
        return new SimilarityScorer(properties.toWeights());
    }

    /**
     * API-key credentials from {@code YOUTUBE_API_KEY}. Startup fails fast if the key is
     * missing. Define another {@link YouTubeCredentials} bean (for example an OAuth bearer) to
     * change how requests are authenticated.
     */
    @Bean
    YouTubeCredentials youTubeCredentials(YouTubeProperties properties) {
        if (properties.apiKey() == null || properties.apiKey().isBlank()) {
            throw new IllegalStateException(
                    "YouTube API key is not configured. Set the YOUTUBE_API_KEY environment variable.");
        }
        LogRedaction.registerSecret(properties.apiKey());
        return new ApiKeyCredentials(properties.apiKey());
    }

    @Bean
    QuotaTracker quotaTracker(QuotaProperties properties, ObjectProvider<DailyQuotaBudget> sharedBudget) {
        DailyQuotaBudget budget = sharedBudget.getIfAvailable();
        return budget != null
                ? new QuotaTracker(budget)
                : new QuotaTracker(properties.dailyBudget(), Clock.systemUTC());
    }

    /**
     * Provider layers, outermost first: cache (a hit is free), retry (429 and 5xx only), quota
     * tracker (charges or refuses every call, including each retry), then the real API client.
     */
    @Bean
    YouTubeProvider youTubeProvider(YouTubeCredentials credentials, YouTubeProperties properties, QuotaTracker quota,
            CacheProperties cache) {
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(properties.connectTimeout()).build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(properties.readTimeout());
        RestClient client = RestClient.builder()
                .baseUrl(YouTubeApiProvider.BASE_URL)
                .requestFactory(requestFactory)
                .requestInterceptor(new CredentialsInterceptor(credentials))
                .build();
        YouTubeProvider charged = new QuotaTrackingProvider(new YouTubeApiProvider(client), quota);
        return new CachingYouTubeProvider(new RetryingYouTubeProvider(charged), cache);
    }
}
