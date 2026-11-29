package com.YoutubeMcp.YoutubeMcp.similarvideo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CachingYouTubeProviderTest {

    private static final String A = "aaaaaaaaaaa";
    private static final String B = "bbbbbbbbbbb";
    private static final String C = "ccccccccccc";
    private static final String D = "ddddddddddd";

    private YouTubeProvider youtube;
    private AtomicLong nanos;
    private CachingYouTubeProvider cache;

    private static VideoMetadata video(String id) {
        return new VideoMetadata(id, "Title " + id, "", List.of(), null, null, null, Instant.EPOCH, null, null);
    }

    @BeforeEach
    void setUp() {
        youtube = mock(YouTubeProvider.class);
        nanos = new AtomicLong();
        cache = new CachingYouTubeProvider(youtube, new CacheProperties(Duration.ofHours(6), Duration.ofMinutes(30)), nanos::get);
    }

    private void advance(Duration duration) {
        nanos.addAndGet(duration.toNanos());
    }

    @Test
    void aRepeatedVideoRequestIsAnsweredFromTheCache() {
        when(youtube.getVideo(A)).thenReturn(video(A));

        cache.getVideo(A);
        cache.getVideo(A);
        cache.getVideo(A);

        verify(youtube, times(1)).getVideo(A);
    }

    @Test
    void anEntryExpiresExactlyAfterTheLifetime() {
        when(youtube.getVideo(A)).thenReturn(video(A));
        cache.getVideo(A);

        advance(Duration.ofHours(6).minusNanos(1));
        cache.getVideo(A);
        verify(youtube, times(1)).getVideo(A);

        advance(Duration.ofNanos(2));
        cache.getVideo(A);
        verify(youtube, times(2)).getVideo(A);
    }

    @Test
    void failuresOtherThanUnavailableAreNeverCached() {
        when(youtube.getVideo(A)).thenThrow(new YouTubeApiException(ErrorCode.RATE_LIMITED)).thenReturn(video(A));

        assertThatThrownBy(() -> cache.getVideo(A)).isInstanceOf(YouTubeApiException.class);
        assertThat(cache.getVideo(A).id()).isEqualTo(A);
        verify(youtube, times(2)).getVideo(A);
    }

    @Test
    void anUnavailableVideoIsRememberedForTheShorterLifetime() {
        when(youtube.getVideo(A)).thenThrow(new VideoUnavailableException());

        assertThatThrownBy(() -> cache.getVideo(A)).isInstanceOf(VideoUnavailableException.class);
        assertThatThrownBy(() -> cache.getVideo(A)).isInstanceOf(VideoUnavailableException.class);
        verify(youtube, times(1)).getVideo(A);

        advance(Duration.ofMinutes(31));
        org.mockito.Mockito.doReturn(video(A)).when(youtube).getVideo(A); // it became public again
        assertThat(cache.getVideo(A).id()).isEqualTo(A);
        verify(youtube, times(2)).getVideo(A);
    }

    @Test
    void aBatchAsksOnlyForWhatIsNotCachedAndKeepsTheRequestedOrder() {
        when(youtube.getVideos(List.of(A, B))).thenReturn(List.of(video(B), video(A)));
        when(youtube.getVideos(List.of(C, D))).thenReturn(List.of(video(C))); // D is unavailable

        assertThat(cache.getVideos(List.of(A, B))).extracting(VideoMetadata::id).containsExactly(A, B);
        List<VideoMetadata> second = cache.getVideos(List.of(C, A, D, B));

        assertThat(second).extracting(VideoMetadata::id).containsExactly(C, A, B);
        verify(youtube).getVideos(List.of(C, D));
    }

    @Test
    void aFullyCachedBatchMakesNoCall() {
        when(youtube.getVideos(List.of(A, B))).thenReturn(List.of(video(A), video(B)));
        cache.getVideos(List.of(A, B));

        cache.getVideos(List.of(B, A));

        verify(youtube, times(1)).getVideos(anyList());
    }

    @Test
    void idsMissingFromABatchAreRememberedAsUnavailable() {
        when(youtube.getVideos(List.of(A, D))).thenReturn(List.of(video(A)));
        cache.getVideos(List.of(A, D));

        assertThat(cache.getVideos(List.of(A, D))).extracting(VideoMetadata::id).containsExactly(A);
        assertThatThrownBy(() -> cache.getVideo(D)).isInstanceOf(VideoUnavailableException.class);
        verify(youtube, times(1)).getVideos(anyList());
        verify(youtube, never()).getVideo(D);
    }

    @Test
    void duplicateIdsInABatchAreAskedForOnce() {
        when(youtube.getVideos(List.of(A))).thenReturn(List.of(video(A)));

        assertThat(cache.getVideos(List.of(A, A, A))).extracting(VideoMetadata::id).containsExactly(A);
        verify(youtube).getVideos(List.of(A));
    }

    @Test
    void videosFetchedInABatchAlsoServeSingleRequests() {
        when(youtube.getVideos(List.of(A))).thenReturn(List.of(video(A)));
        cache.getVideos(List.of(A));

        assertThat(cache.getVideo(A).id()).isEqualTo(A);
        verify(youtube, never()).getVideo(anyString());
    }

    @Test
    void searchesAreCachedPerQueryAndSize() {
        when(youtube.searchVideoIds(anyString(), anyInt())).thenReturn(List.of(A));

        cache.searchVideoIds("pasta", 50);
        cache.searchVideoIds("pasta", 50);
        cache.searchVideoIds("pasta", 10);
        cache.searchVideoIds("guitar", 50);

        verify(youtube, times(3)).searchVideoIds(anyString(), anyInt());
    }

    @Test
    void aCachedSearchResultCannotBeChangedByTheCaller() {
        when(youtube.searchVideoIds("pasta", 50)).thenReturn(new java.util.ArrayList<>(List.of(A)));

        List<String> first = cache.searchVideoIds("pasta", 50);

        assertThatThrownBy(() -> first.add(B)).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void searchesExpireToo() {
        when(youtube.searchVideoIds(anyString(), anyInt())).thenReturn(List.of(A));
        cache.searchVideoIds("pasta", 50);

        advance(Duration.ofHours(6).plusSeconds(1));
        cache.searchVideoIds("pasta", 50);

        verify(youtube, times(2)).searchVideoIds("pasta", 50);
    }

    @Test
    void theDefaultLifetimeIsSixHours() {
        assertThat(CachingYouTubeProvider.DEFAULT_TTL).isEqualTo(Duration.ofHours(6));
        assertThat(TimeUnit.NANOSECONDS.toHours(CacheProperties.MAX_TTL.toNanos())).isEqualTo(24);
    }
}
