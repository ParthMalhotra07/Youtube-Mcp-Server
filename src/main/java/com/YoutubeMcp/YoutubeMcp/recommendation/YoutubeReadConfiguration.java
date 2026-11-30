package com.YoutubeMcp.YoutubeMcp.recommendation;

import java.net.http.HttpClient;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import com.YoutubeMcp.YoutubeMcp.WorkflowLimits;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;

@Configuration
@Profile("youtube")
public class YoutubeReadConfiguration {
    @Bean
    DailyQuotaBudget youtubeQuotaBudget(@Value("${youtube.quota.daily-budget:10000}") int limit,
                                        @Value("${youtube.quota.state-file:.local/youtube-quota.properties}") String stateFile) {
        return new DailyQuotaBudget(limit, Path.of(stateFile), Clock.systemUTC());
    }

    @Bean
    YoutubeApi youtubeApi() {
        var http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3))
                .followRedirects(HttpClient.Redirect.NEVER).build();
        var factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(Duration.ofSeconds(5));
        return new YoutubeHttpApi(RestClient.builder().requestFactory(factory).build(), new ObjectMapper());
    }

    @Bean
    YoutubeAccountReader youtubeAccountReader(YoutubeApi api, YoutubeTokenSource tokens, DailyQuotaBudget budget,
                                               WorkflowLimits limits) {
        return new YoutubeAccountReader(api, tokens, budget, limits);
    }
}
