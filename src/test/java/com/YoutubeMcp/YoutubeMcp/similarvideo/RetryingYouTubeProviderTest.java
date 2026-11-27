package com.YoutubeMcp.YoutubeMcp.similarvideo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class RetryingYouTubeProviderTest {

    private static final String A = "aaaaaaaaaaa";

    private YouTubeProvider youtube;
    private List<Duration> waits;

    private static VideoMetadata video(String id) {
        return new VideoMetadata(id, "t", "", List.of(), null, null, null, Instant.EPOCH, null, null);
    }

    private RetryingYouTubeProvider retrying(YouTubeProvider delegate, double random) {
        return new RetryingYouTubeProvider(delegate, waits::add, () -> random);
    }

    @BeforeEach
    void setUp() {
        youtube = mock(YouTubeProvider.class);
        waits = new ArrayList<>();
    }

    @AfterEach
    void clearInterruptFlag() {
        Thread.interrupted();
    }

    @Test
    void aSuccessfulCallIsNotRetried() {
        when(youtube.getVideo(A)).thenReturn(video(A));

        retrying(youtube, 0.5).getVideo(A);

        verify(youtube, times(1)).getVideo(A);
        assertThat(waits).isEmpty();
    }

    @Test
    void recoversAfterARateLimitAndAnOutageWithGrowingWaits() {
        when(youtube.getVideo(A))
                .thenThrow(new YouTubeApiException(ErrorCode.RATE_LIMITED))
                .thenThrow(new YouTubeApiException(ErrorCode.UPSTREAM_UNAVAILABLE))
                .thenReturn(video(A));

        assertThat(retrying(youtube, 0.5).getVideo(A).id()).isEqualTo(A);

        verify(youtube, times(3)).getVideo(A);
        assertThat(waits).containsExactly(Duration.ofMillis(250), Duration.ofMillis(500));
    }

    @Test
    void givesUpAfterTwoRetriesWithTheLastFailure() {
        doThrow(new YouTubeApiException(ErrorCode.RATE_LIMITED)).when(youtube).searchVideoIds(anyString(), anyInt());

        assertThatThrownBy(() -> retrying(youtube, 0.5).searchVideoIds("q", 5))
                .isInstanceOfSatisfying(YouTubeApiException.class,
                        e -> assertThat(e.errorCode()).isEqualTo(ErrorCode.RATE_LIMITED));

        verify(youtube, times(3)).searchVideoIds("q", 5);
        assertThat(waits).hasSize(2);
    }

    @Test
    void batchFetchesAreRetriedToo() {
        when(youtube.getVideos(anyList()))
                .thenThrow(new YouTubeApiException(ErrorCode.UPSTREAM_UNAVAILABLE))
                .thenReturn(List.of(video(A)));

        assertThat(retrying(youtube, 0.5).getVideos(List.of(A))).hasSize(1);
        verify(youtube, times(2)).getVideos(anyList());
    }

    @ParameterizedTest
    @EnumSource(value = ErrorCode.class, mode = EnumSource.Mode.EXCLUDE, names = {"RATE_LIMITED", "UPSTREAM_UNAVAILABLE"})
    void everyOtherFailureIsNotRetried(ErrorCode code) {
        doThrow(new YouTubeApiException(code)).when(youtube).getVideo(A);

        assertThatThrownBy(() -> retrying(youtube, 0.5).getVideo(A)).isInstanceOf(YouTubeApiException.class);

        verify(youtube, times(1)).getVideo(A);
        assertThat(waits).isEmpty();
    }

    @Test
    void anUnavailableVideoIsNotRetried() {
        doThrow(new VideoUnavailableException()).when(youtube).getVideo(A);

        assertThatThrownBy(() -> retrying(youtube, 0.5).getVideo(A)).isInstanceOf(VideoUnavailableException.class);
        verify(youtube, times(1)).getVideo(A);
    }

    @ParameterizedTest
    @CsvSource({
            "1, 0.0, 125",
            "1, 0.5, 250",
            "1, 0.999, 374",
            "2, 0.0, 250",
            "2, 0.5, 500",
            "2, 0.999, 749"
    })
    void theWaitDoublesPerRetryWithJitterBetweenHalfAndOneAndAHalf(int retry, double random, long expectedMillis) {
        assertThat(retrying(youtube, random).delayBefore(retry)).isEqualTo(Duration.ofMillis(expectedMillis));
    }

    @Test
    void everyRetryPassesThroughTheQuotaAndIsRefusedWhenTheBudgetRunsOut() {
        doThrow(new YouTubeApiException(ErrorCode.RATE_LIMITED)).when(youtube).searchVideoIds(anyString(), anyInt());
        QuotaTracker quota = new QuotaTracker(250, Clock.systemUTC());
        RetryingYouTubeProvider provider = retrying(new QuotaTrackingProvider(youtube, quota), 0.5);

        assertThatThrownBy(() -> provider.searchVideoIds("q", 5)).isInstanceOf(QuotaBudgetExceededException.class);

        verify(youtube, times(2)).searchVideoIds("q", 5); // the third attempt never reached YouTube
        assertThat(quota.remaining()).isEqualTo(50);
    }

    @Test
    void beingInterruptedWhileWaitingStopsAndKeepsTheInterruptFlag() {
        doThrow(new YouTubeApiException(ErrorCode.RATE_LIMITED)).when(youtube).getVideo(A);
        RetryingYouTubeProvider provider = new RetryingYouTubeProvider(youtube, d -> {
            throw new InterruptedException();
        }, () -> 0.5);

        assertThatThrownBy(() -> provider.getVideo(A)).isInstanceOfSatisfying(YouTubeApiException.class,
                e -> assertThat(e.errorCode()).isEqualTo(ErrorCode.RATE_LIMITED));

        assertThat(Thread.currentThread().isInterrupted()).isTrue();
        verify(youtube, times(1)).getVideo(A);
    }

    @Test
    void retriesAtMostTwiceOnlyForRateLimitsAndOutages() {
        assertThat(RetryingYouTubeProvider.MAX_RETRIES).isEqualTo(2);
        assertThat(RetryingYouTubeProvider.RETRYABLE).containsExactlyInAnyOrder(ErrorCode.RATE_LIMITED,
                ErrorCode.UPSTREAM_UNAVAILABLE);
    }
}
