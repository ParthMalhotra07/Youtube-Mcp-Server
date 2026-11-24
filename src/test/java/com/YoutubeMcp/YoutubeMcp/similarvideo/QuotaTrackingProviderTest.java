package com.YoutubeMcp.YoutubeMcp.similarvideo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class QuotaTrackingProviderTest {

    private static final String ID = "abcdEFGhi12";

    private YouTubeProvider inner;
    private QuotaTracker quota;

    @BeforeEach
    void setUp() {
        inner = mock(YouTubeProvider.class);
        quota = new QuotaTracker(1_000, Clock.systemUTC());
    }

    private QuotaTrackingProvider provider() {
        return new QuotaTrackingProvider(inner, quota);
    }

    @Test
    void getVideoCostsOneUnit() {
        VideoMetadata video = new VideoMetadata(ID, "T", "", List.of(), null, null, null, null, null, null);
        when(inner.getVideo(ID)).thenReturn(video);

        assertThat(provider().getVideo(ID)).isSameAs(video);
        assertThat(quota.remaining()).isEqualTo(999);
    }

    @Test
    void searchCostsOneHundredUnits() {
        when(inner.searchVideoIds("pasta", 10)).thenReturn(List.of(ID));

        assertThat(provider().searchVideoIds("pasta", 10)).containsExactly(ID);
        assertThat(quota.remaining()).isEqualTo(900);
    }

    @Test
    void batchFetchCostsOneUnitNoMatterHowManyIds() {
        provider().getVideos(List.of(ID, "bbbbbbbbbbb", "ccccccccccc"));

        assertThat(quota.remaining()).isEqualTo(999);
    }

    @Test
    void emptyBatchCostsNothingAndMakesNoCall() {
        assertThat(provider().getVideos(List.of())).isEmpty();

        assertThat(quota.remaining()).isEqualTo(1_000);
        verifyNoInteractions(inner);
    }

    @Test
    void refusesACallTheBudgetCannotCoverWithoutReachingTheApi() {
        QuotaTracker tight = new QuotaTracker(150, Clock.systemUTC());
        QuotaTrackingProvider provider = new QuotaTrackingProvider(inner, tight);
        provider.searchVideoIds("q", 5);

        assertThatThrownBy(() -> provider.searchVideoIds("q", 5))
                .isInstanceOf(QuotaBudgetExceededException.class);

        verify(inner).searchVideoIds("q", 5); // only the first call got through
        verifyNoMoreInteractions(inner);
        assertThat(tight.remaining()).isEqualTo(50);
    }

    @Test
    void aFailedCallIsStillCharged() {
        when(inner.getVideo(ID)).thenThrow(new VideoUnavailableException());

        assertThatThrownBy(() -> provider().getVideo(ID)).isInstanceOf(VideoUnavailableException.class);

        assertThat(quota.remaining()).isEqualTo(999);
    }

    @Test
    void chargesBeforeCallingSoANetworkFailureCannotHideUsage() {
        when(inner.searchVideoIds("q", 5)).thenThrow(new YouTubeApiException(ErrorCode.NETWORK_ERROR));

        assertThatThrownBy(() -> provider().searchVideoIds("q", 5)).isInstanceOf(YouTubeApiException.class);

        assertThat(quota.remaining()).isEqualTo(900);
    }
}
