package com.YoutubeMcp.YoutubeMcp.similarvideo;

import java.time.Clock;
import java.time.Duration;
import org.springframework.web.client.RestClient;

/**
 * Builds the full real similar-video stack for tests: API client, retry (without real waiting),
 * quota tracker, cache, candidate service, scorer, service and MCP tool. Only the HTTP transport is
 * supplied by the test, usually a mock server, so nothing reaches the network (TQ-5).
 *
 * <pre>{@code
 * var stack = SimilarVideoTestStack.over(restClientBuilder).budget(101).build();
 * stack.tool().findSimilarVideos("abcdEFGhi12", 10);
 * }</pre>
 *
 * Call {@link #close()} (or use try-with-resources) to stop the service's worker threads.
 */
public final class SimilarVideoTestStack implements AutoCloseable {

    private final QuotaTracker quota;
    private final YouTubeProvider provider;
    private final SimilarVideoService service;
    private final SimilarVideosTool tool;

    private SimilarVideoTestStack(RestClient client, int budget, Duration timeLimit) {
        this.quota = new QuotaTracker(budget, Clock.systemUTC());
        YouTubeProvider charged = new QuotaTrackingProvider(new YouTubeApiProvider(client), quota);
        this.provider = new CachingYouTubeProvider(new RetryingYouTubeProvider(charged, delay -> { }, () -> 0.5),
                new CacheProperties(null, null));
        this.service = new SimilarVideoService(provider, new CandidateService(provider, quota),
                new SimilarityScorer(ScoringWeights.DEFAULT), quota,
                new SimilarityProperties(null, null, null, null, null, null, null), timeLimit);
        this.tool = new SimilarVideosTool(service);
    }

    /** Starts a stack whose HTTP calls go through the given builder (bind a mock server to it first). */
    public static Builder over(RestClient.Builder restClientBuilder) {
        return new Builder(restClientBuilder);
    }

    public QuotaTracker quota() {
        return quota;
    }

    public YouTubeProvider provider() {
        return provider;
    }

    public SimilarVideoService service() {
        return service;
    }

    public SimilarVideosTool tool() {
        return tool;
    }

    @Override
    public void close() {
        service.destroy();
    }

    /** Options: daily budget (default 10,000) and response time limit (default 15 s). */
    public static final class Builder {

        private final RestClient.Builder restClientBuilder;
        private int budget = 10_000;
        private Duration timeLimit = SimilarVideoService.RESPONSE_TIME_LIMIT;

        private Builder(RestClient.Builder restClientBuilder) {
            this.restClientBuilder = restClientBuilder;
        }

        public Builder budget(int units) {
            this.budget = units;
            return this;
        }

        public Builder timeLimit(Duration limit) {
            this.timeLimit = limit;
            return this;
        }

        public SimilarVideoTestStack build() {
            return new SimilarVideoTestStack(restClientBuilder.build(), budget, timeLimit);
        }
    }
}
