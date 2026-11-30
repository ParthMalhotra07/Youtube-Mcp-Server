package com.YoutubeMcp.YoutubeMcp.similarchannel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import com.YoutubeMcp.YoutubeMcp.similarvideo.CacheProperties;
import com.YoutubeMcp.YoutubeMcp.similarvideo.QuotaBudgetExceededException;
import com.YoutubeMcp.YoutubeMcp.similarvideo.QuotaTracker;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class ChannelDecoratorsTest {

    private static final String ID_A = "UCaaaaaaaaaaaaaaaaaaaaaa";
    private static final String ID_B = "UCbbbbbbbbbbbbbbbbbbbbbb";

    private static ChannelMetadata channel(String id) {
        return new ChannelMetadata(id, "Title " + id, "Desc", List.of(), "US", "en", 100L, 10L);
    }

    @Test
    void cachingProviderServesRepeatedHitsWithZeroQuota() {
        ChannelProvider delegate = mock(ChannelProvider.class);
        QuotaTracker quota = new QuotaTracker(1_000, Clock.systemUTC());
        ChannelProvider charged = new QuotaTrackingChannelProvider(delegate, quota);
        AtomicLong nanos = new AtomicLong();
        CachingChannelProvider cached = new CachingChannelProvider(
                charged, new CacheProperties(Duration.ofHours(6), Duration.ofMinutes(30)), nanos::get);

        when(delegate.getChannelByHandle("@MyChan")).thenReturn(channel(ID_A));
        when(delegate.searchChannelIds("title", 50)).thenReturn(List.of(ID_B));
        when(delegate.getChannels(List.of(ID_B))).thenReturn(List.of(channel(ID_B)));

        cached.getChannelByHandle("@MyChan");
        cached.searchChannelIds("title", 50);
        cached.getChannels(List.of(ID_B));
        assertThat(quota.remaining()).isEqualTo(1_000 - 102);

        // Cache hits cost 0 quota and make 0 delegate calls
        cached.getChannelByHandle("@mychan");
        cached.getChannelById(ID_A); // populated from handle lookup
        cached.searchChannelIds("title", 50);
        cached.getChannels(List.of(ID_B));

        assertThat(quota.remaining()).isEqualTo(1_000 - 102);
        verify(delegate, times(1)).getChannelByHandle("@MyChan");
        verify(delegate, times(0)).getChannelById(ID_A);
        verify(delegate, times(1)).searchChannelIds("title", 50);
        verify(delegate, times(1)).getChannels(List.of(ID_B));
    }

    @Test
    void cachingProviderRemembersUnavailableChannelsForUnavailableTtl() {
        ChannelProvider delegate = mock(ChannelProvider.class);
        QuotaTracker quota = new QuotaTracker(1_000, Clock.systemUTC());
        CachingChannelProvider cached = new CachingChannelProvider(
                new QuotaTrackingChannelProvider(delegate, quota),
                new CacheProperties(Duration.ofHours(6), Duration.ofMinutes(30)),
                new AtomicLong()::get);

        when(delegate.getChannelById(ID_A)).thenThrow(new ChannelUnavailableException());

        assertThatThrownBy(() -> cached.getChannelById(ID_A)).isInstanceOf(ChannelUnavailableException.class);
        assertThatThrownBy(() -> cached.getChannelById(ID_A)).isInstanceOf(ChannelUnavailableException.class);

        verify(delegate, times(1)).getChannelById(ID_A);
        assertThat(quota.remaining()).isEqualTo(999);
    }

    @Test
    void retryingProviderChargesEveryAttemptReachingYoutubeAndStopsWhenBudgetRunsOut() {
        ChannelProvider delegate = mock(ChannelProvider.class);
        when(delegate.searchChannelIds("ai", 50))
                .thenThrow(new ChannelApiException(ChannelErrorCode.RATE_LIMITED));

        QuotaTracker quota = new QuotaTracker(250, Clock.systemUTC());
        RetryingChannelProvider retrying = new RetryingChannelProvider(
                new QuotaTrackingChannelProvider(delegate, quota), d -> {}, () -> 0.5);

        assertThatThrownBy(() -> retrying.searchChannelIds("ai", 50))
                .isInstanceOf(QuotaBudgetExceededException.class);

        verify(delegate, times(2)).searchChannelIds("ai", 50);
        assertThat(quota.remaining()).isEqualTo(50);
    }

    @Test
    void retryingProviderRecoversAfterTransientErrorAndChargesRealAttempts() {
        ChannelProvider delegate = mock(ChannelProvider.class);
        when(delegate.getChannelById(ID_A))
                .thenThrow(new ChannelApiException(ChannelErrorCode.UPSTREAM_UNAVAILABLE))
                .thenReturn(channel(ID_A));

        QuotaTracker quota = new QuotaTracker(1_000, Clock.systemUTC());
        RetryingChannelProvider retrying = new RetryingChannelProvider(
                new QuotaTrackingChannelProvider(delegate, quota), d -> {}, () -> 0.5);

        assertThat(retrying.getChannelById(ID_A).id()).isEqualTo(ID_A);
        verify(delegate, times(2)).getChannelById(ID_A);
        assertThat(quota.remaining()).isEqualTo(998);
    }

    @Test
    void emptyBatchCostsZeroQuotaAndMakesNoApiCall() {
        ChannelProvider delegate = mock(ChannelProvider.class);
        QuotaTracker quota = new QuotaTracker(100, Clock.systemUTC());
        QuotaTrackingChannelProvider tracked = new QuotaTrackingChannelProvider(delegate, quota);

        assertThat(tracked.getChannels(List.of())).isEmpty();
        assertThat(quota.remaining()).isEqualTo(100);
        verifyNoInteractions(delegate);
        verifyNoMoreInteractions(delegate);
    }
}

