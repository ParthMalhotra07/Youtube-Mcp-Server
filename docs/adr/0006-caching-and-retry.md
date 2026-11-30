# ADR 0006 — Cache answers and retry briefly, in a fixed order around the quota tracker

**Status:** Implemented on the similar-video discovery branch.

Repeated requests should not pay quota again (NFR-P03), short YouTube outages should not fail a request (NFR-Q02), every call including a retry must be counted before it is sent (NFR-P04), and cached data must not be older than 24 hours (SRS 6.1).

Wrap the API client in three layers, outermost first: an in-memory Caffeine cache (6 hours by default, at most 24; an unavailable video is remembered for 30 minutes), a retry layer (only rate limiting and 5xx, at most two retries, 250 ms then 500 ms with jitter), and the quota tracker. The order is the decision: a cache hit never reaches the quota tracker, so it is free, and every retry passes through the quota tracker, so it is charged or refused before it is sent.

The layers are explicit classes rather than Spring's `@Cacheable` and `@Retryable`, because the order matters and annotations hide it in proxy configuration. Network errors and timeouts are not retried, to stay inside the 15-second response limit. The service still checks the full 102 units before starting, even when the answer would come from the cache. The cache is per server process. This adds the `caffeine` dependency, with its version managed by Spring Boot.

Evidence: [CachingYouTubeProviderTest](../../src/test/java/com/YoutubeMcp/YoutubeMcp/similarvideo/CachingYouTubeProviderTest.java), [RetryingYouTubeProviderTest](../../src/test/java/com/YoutubeMcp/YoutubeMcp/similarvideo/RetryingYouTubeProviderTest.java), [NegativeScenarioTest](../../src/test/java/com/YoutubeMcp/YoutubeMcp/similarvideo/NegativeScenarioTest.java). Distilled brain notes: [Caching and retry](../../brain/resources/caching-and-retry-for-youtube-calls.md), [Quota costs](../../brain/resources/youtube-quota-costs.md).
