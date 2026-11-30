package com.YoutubeMcp.YoutubeMcp.similarchannel;

import java.time.Duration;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;

/**
 * Retries transient channel API failures (429 rate-limited and 5xx upstream unavailable) up to
 * {@value #MAX_RETRIES} times with exponential backoff and random jitter. Sits outside
 * {@link QuotaTrackingChannelProvider} so every retry reaching YouTube is charged to the quota.
 */
public final class RetryingChannelProvider implements ChannelProvider {

    static final int MAX_RETRIES = 2;
    static final Duration BASE_DELAY = Duration.ofMillis(250);
    static final Set<ChannelErrorCode> RETRYABLE =
            EnumSet.of(ChannelErrorCode.RATE_LIMITED, ChannelErrorCode.UPSTREAM_UNAVAILABLE);

    @FunctionalInterface
    interface Sleeper {
        void sleep(Duration duration) throws InterruptedException;
    }

    private final ChannelProvider delegate;
    private final Sleeper sleeper;
    private final DoubleSupplier random;

    public RetryingChannelProvider(ChannelProvider delegate) {
        this(delegate, Thread::sleep, () -> ThreadLocalRandom.current().nextDouble());
    }

    RetryingChannelProvider(ChannelProvider delegate, Sleeper sleeper, DoubleSupplier random) {
        this.delegate = delegate;
        this.sleeper = sleeper;
        this.random = random;
    }

    @Override
    public ChannelMetadata getChannelById(String channelId) {
        return withRetry(() -> delegate.getChannelById(channelId));
    }

    @Override
    public ChannelMetadata getChannelByHandle(String handle) {
        return withRetry(() -> delegate.getChannelByHandle(handle));
    }

    @Override
    public ChannelMetadata getChannelByUsername(String username) {
        return withRetry(() -> delegate.getChannelByUsername(username));
    }

    @Override
    public List<String> searchChannelIds(String query, int maxResults) {
        return withRetry(() -> delegate.searchChannelIds(query, maxResults));
    }

    @Override
    public List<ChannelMetadata> getChannels(List<String> channelIds) {
        return withRetry(() -> delegate.getChannels(channelIds));
    }

    private <T> T withRetry(Supplier<T> call) {
        for (int attempt = 0; ; attempt++) {
            try {
                return call.get();
            } catch (ChannelApiException e) {
                if (!RETRYABLE.contains(e.code()) || attempt == MAX_RETRIES) {
                    throw e;
                }
                pause(delayBefore(attempt + 1), e);
            }
        }
    }

    Duration delayBefore(int retry) {
        double factor = 0.5 + random.getAsDouble();
        long millis = (long) (BASE_DELAY.toMillis() * Math.pow(2, retry - 1) * factor);
        return Duration.ofMillis(millis);
    }

    private void pause(Duration delay, ChannelApiException cause) {
        try {
            sleeper.sleep(delay);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw cause;
        }
    }
}

