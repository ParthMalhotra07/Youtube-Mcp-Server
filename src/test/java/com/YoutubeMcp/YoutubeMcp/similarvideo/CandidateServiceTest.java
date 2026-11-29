package com.YoutubeMcp.YoutubeMcp.similarvideo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.YoutubeMcp.YoutubeMcp.WorkflowLimits;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CandidateServiceTest {

    private static final String SOURCE_ID = "srcVideo001";

    private YouTubeProvider provider;
    private QuotaTracker quota;
    private CandidateService service;

    @BeforeEach
    void setUp() {
        provider = mock(YouTubeProvider.class);
        quota = new QuotaTracker(10_000, Clock.systemUTC());
        service = new CandidateService(provider, quota);
    }

    private static VideoMetadata video(String id) {
        return new VideoMetadata(id, "Title " + id, "", List.of("tag"), null, null, null, Instant.EPOCH, null, null);
    }

    private static String id(int i) {
        return String.format("v%010d", i);
    }

    private static List<VideoMetadata> asVideos(List<String> ids) {
        return ids.stream().map(CandidateServiceTest::video).toList();
    }

    @Test
    void honoursALowerDeploymentCandidateLimit() {
        var boundedService = new CandidateService(provider, quota, new WorkflowLimits(3, 1));
        when(provider.searchVideoIds(anyString(), anyInt())).thenReturn(List.of());

        boundedService.findCandidates(video(SOURCE_ID), 25);

        verify(provider).searchVideoIds(anyString(), eq(3));
    }

    @Test
    void overBudgetIsRejectedBeforeAnyApiCall() {
        CandidateService tight = new CandidateService(provider, new QuotaTracker(100, Clock.systemUTC()));

        assertThatThrownBy(() -> tight.findCandidates(video(SOURCE_ID), 10))
                .isInstanceOf(QuotaBudgetExceededException.class);

        verifyNoInteractions(provider);
    }

    @Test
    void overBudgetErrorReportsWhatWasNeededAndWhatIsLeft() {
        CandidateService tight = new CandidateService(provider, new QuotaTracker(100, Clock.systemUTC()));

        assertThatThrownBy(() -> tight.findCandidates(video(SOURCE_ID), 10))
                .isInstanceOfSatisfying(QuotaBudgetExceededException.class, e -> {
                    assertThat(e.required()).isEqualTo(101);
                    assertThat(e.remaining()).isEqualTo(100);
                });
    }

    @Test
    void returnsFetchedCandidatesInSearchOrder() {
        List<String> ids = List.of("aaaaaaaaaaa", "bbbbbbbbbbb", "ccccccccccc");
        when(provider.searchVideoIds(anyString(), anyInt())).thenReturn(ids);
        when(provider.getVideos(ids)).thenReturn(asVideos(ids));

        CandidateResult result = service.findCandidates(video(SOURCE_ID), 10);

        assertThat(result.candidates()).extracting(VideoMetadata::id).containsExactlyElementsOf(ids);
        assertThat(result.unavailableCount()).isZero();
        assertThat(result.notices()).isEmpty();
    }

    @Test
    void searchesWithTheQueryBuiltFromTheSource() {
        when(provider.searchVideoIds(anyString(), anyInt())).thenReturn(List.of());
        VideoMetadata source = new VideoMetadata(SOURCE_ID, "Cook Pasta", "", List.of("italian"), null, null, null,
                Instant.EPOCH, null, null);

        service.findCandidates(source, 10);

        verify(provider).searchVideoIds("cook pasta italian", 10);
    }

    @Test
    void theSourceVideoIsNeverACandidate() {
        List<String> found = List.of(SOURCE_ID, "aaaaaaaaaaa");
        when(provider.searchVideoIds(anyString(), anyInt())).thenReturn(found);
        when(provider.getVideos(List.of("aaaaaaaaaaa"))).thenReturn(asVideos(List.of("aaaaaaaaaaa")));

        CandidateResult result = service.findCandidates(video(SOURCE_ID), 10);

        assertThat(result.candidates()).extracting(VideoMetadata::id).containsExactly("aaaaaaaaaaa");
        verify(provider).getVideos(List.of("aaaaaaaaaaa")); // the source id is not even requested
    }

    @Test
    void theSourceVideoIsRemovedEvenIfTheFetchReturnsIt() {
        when(provider.searchVideoIds(anyString(), anyInt())).thenReturn(List.of("aaaaaaaaaaa"));
        when(provider.getVideos(anyList())).thenReturn(asVideos(List.of("aaaaaaaaaaa", SOURCE_ID)));

        CandidateResult result = service.findCandidates(video(SOURCE_ID), 10);

        assertThat(result.candidates()).extracting(VideoMetadata::id).containsExactly("aaaaaaaaaaa");
    }

    @Test
    void duplicateIdsAreRequestedOnceAndDuplicateResultsKeptOnce() {
        when(provider.searchVideoIds(anyString(), anyInt()))
                .thenReturn(List.of("aaaaaaaaaaa", "bbbbbbbbbbb", "aaaaaaaaaaa"));
        when(provider.getVideos(List.of("aaaaaaaaaaa", "bbbbbbbbbbb")))
                .thenReturn(asVideos(List.of("aaaaaaaaaaa", "bbbbbbbbbbb", "aaaaaaaaaaa")));

        CandidateResult result = service.findCandidates(video(SOURCE_ID), 10);

        assertThat(result.candidates()).extracting(VideoMetadata::id).containsExactly("aaaaaaaaaaa", "bbbbbbbbbbb");
    }

    @Test
    void emptySearchGivesAnExplanationAndSkipsTheFetch() {
        when(provider.searchVideoIds(anyString(), anyInt())).thenReturn(List.of());

        CandidateResult result = service.findCandidates(video(SOURCE_ID), 10);

        assertThat(result.candidates()).isEmpty();
        assertThat(result.notices()).containsExactly("No candidate videos were found for this video.");
        verify(provider, never()).getVideos(anyList());
    }

    @Test
    void aSearchThatOnlyFindsTheSourceCountsAsEmpty() {
        when(provider.searchVideoIds(anyString(), anyInt())).thenReturn(List.of(SOURCE_ID));

        CandidateResult result = service.findCandidates(video(SOURCE_ID), 10);

        assertThat(result.candidates()).isEmpty();
        assertThat(result.notices()).hasSize(1);
        verify(provider, never()).getVideos(anyList());
    }

    @Test
    void candidatesDeletedBetweenSearchAndFetchAreDroppedAndCounted() {
        List<String> ids = List.of("aaaaaaaaaaa", "bbbbbbbbbbb", "ccccccccccc");
        when(provider.searchVideoIds(anyString(), anyInt())).thenReturn(ids);
        when(provider.getVideos(ids)).thenReturn(asVideos(List.of("aaaaaaaaaaa", "ccccccccccc")));

        CandidateResult result = service.findCandidates(video(SOURCE_ID), 10);

        assertThat(result.candidates()).extracting(VideoMetadata::id).containsExactly("aaaaaaaaaaa", "ccccccccccc");
        assertThat(result.unavailableCount()).isEqualTo(1);
        assertThat(result.notices()).containsExactly("1 candidate video(s) were unavailable and skipped.");
    }

    @Test
    void everyCandidateGoneGivesAnEmptyListWithACount() {
        List<String> ids = List.of("aaaaaaaaaaa", "bbbbbbbbbbb");
        when(provider.searchVideoIds(anyString(), anyInt())).thenReturn(ids);
        when(provider.getVideos(ids)).thenReturn(List.of());

        CandidateResult result = service.findCandidates(video(SOURCE_ID), 10);

        assertThat(result.candidates()).isEmpty();
        assertThat(result.unavailableCount()).isEqualTo(2);
    }

    @Test
    void fetchesAtMostFiftyEvenIfTheProviderReturnsExtraIds() {
        List<String> ids = IntStream.range(0, 120).mapToObj(CandidateServiceTest::id).toList();
        when(provider.searchVideoIds(anyString(), anyInt())).thenReturn(ids);
        when(provider.getVideos(anyList())).thenAnswer(call -> asVideos(call.getArgument(0)));

        CandidateResult result = service.findCandidates(video(SOURCE_ID), 50);

        verify(provider, times(1)).getVideos(ids.subList(0, 50));
        assertThat(result.candidates()).hasSize(50);
    }

    @ParameterizedTest
    @CsvSource({
            "500, 50",
            "51, 50",
            "50, 50",
            "10, 10",
            "1, 1",
            "0, 1",
            "-3, 1"
    })
    void requestedCandidateCountIsClampedToOneToFifty(int requested, int searched) {
        when(provider.searchVideoIds(anyString(), anyInt())).thenReturn(new ArrayList<>());

        service.findCandidates(video(SOURCE_ID), requested);

        verify(provider).searchVideoIds(anyString(), eq(searched));
    }

    @Test
    void theQuotaCheckUsesTheClampedCountNotTheRequestedOne() {
        // 500 requested is clamped to 50, which needs 101 units, so a budget of 101 is enough
        CandidateService exact = new CandidateService(provider, new QuotaTracker(101, Clock.systemUTC()));
        when(provider.searchVideoIds(anyString(), anyInt())).thenReturn(List.of());

        exact.findCandidates(video(SOURCE_ID), 500);

        verify(provider).searchVideoIds(anyString(), eq(50));
    }

    @Test
    void providerFailuresPassThroughUnchanged() {
        when(provider.searchVideoIds(anyString(), anyInt())).thenThrow(new YouTubeApiException(ErrorCode.RATE_LIMITED));

        assertThatThrownBy(() -> service.findCandidates(video(SOURCE_ID), 10))
                .isInstanceOfSatisfying(YouTubeApiException.class,
                        e -> assertThat(e.errorCode()).isEqualTo(ErrorCode.RATE_LIMITED));
    }
}
