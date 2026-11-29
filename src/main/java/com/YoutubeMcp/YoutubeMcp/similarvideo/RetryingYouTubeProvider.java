package com.YoutubeMcp.YoutubeMcp.similarvideo;

import java.time.Duration;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;

/**
 * Tries a call again when YouTube says it is briefly overloaded (rate limited, 429) or failing
 * (5xx): at most {@value #MAX_RETRIES} more times, waiting longer each time with random jitter so
 * many clients do not retry in step.
 *
 * <p>It sits outside the quota layer, so every retry passes through the quota tracker and is charged
 * (or refused) before it is sent (NFR-P04). Other failures, such as an unavailable video, an invalid
 * key or a used-up quota, are not retried: trying again would not help.
 */
public final class RetryingYouTubeProvider implements YouTubeProvider {

    static final int MAX_RETRIES = 2;
    static final Duration BASE_DELAY = Duration.ofMillis(250);
    static final Set<ErrorCode> RETRYABLE = EnumSet.of(ErrorCode.RATE_LIMITED, ErrorCode.UPSTREAM_UNAVAILABLE);

    /** Waits between attempts; replaceable in tests so they do not really sleep. */
    @FunctionalInterface
    interface Sleeper {
        void sleep(Duration duration) throws InterruptedException;
    }

    private final YouTubeProvider delegate;
    private final Sleeper sleeper;
    private final DoubleSupplier random;

    public RetryingYouTubeProvider(YouTubeProvider delegate) {
        this(delegate, duration -> Thread.sleep(duration), () -> ThreadLocalRandom.current().nextDouble());
    }

    RetryingYouTubeProvider(YouTubeProvider delegate, Sleeper sleeper, DoubleSupplier random) {
        this.delegate = delegate;
        this.sleeper = sleeper;
        this.random = random;
    }

    @Override
    public VideoMetadata getVideo(String videoId) {
        return withRetry(() -> delegate.getVideo(videoId));
    }

    @Override
    public List<String> searchVideoIds(String query, int maxResults) {
        return withRetry(() -> delegate.searchVideoIds(query, maxResults));
    }

    @Override
    public List<VideoMetadata> getVideos(List<String> videoIds) {
        return withRetry(() -> delegate.getVideos(videoIds));
    }

    private <T> T withRetry(Supplier<T> call) {
        for (int attempt = 0; ; attempt++) {
            try {
                return call.get();
            } catch (YouTubeApiException e) {
                if (!RETRYABLE.contains(e.errorCode()) || attempt == MAX_RETRIES) {
                    throw e;
                }
                pause(delayBefore(attempt + 1), e);
            }
        }
    }

    /** Base delay doubled for each retry, times a random factor from 0.5 to 1.5. */
    Duration delayBefore(int retry) {
        double factor = 0.5 + random.getAsDouble();
        long millis = (long) (BASE_DELAY.toMillis() * Math.pow(2, retry - 1) * factor);
        return Duration.ofMillis(millis);
    }

    private void pause(Duration delay, YouTubeApiException cause) {
        try {
            sleeper.sleep(delay);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw cause;
        }
    }
}
