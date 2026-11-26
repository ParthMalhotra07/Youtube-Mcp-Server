package com.YoutubeMcp.YoutubeMcp.similarvideo;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RankerTest {

    private static final SimilaritySignals SIGNALS = new SimilaritySignals(0.0, null, null, null, null, null);

    private static ScoredVideo scored(String id, double score, Instant publishedAt) {
        var video = new VideoMetadata(id, "t", "", List.of(), null, null, null, publishedAt, null, null);
        return new ScoredVideo(video, score, SIGNALS, 1.0);
    }

    private static List<String> ids(List<ScoredVideo> ranked) {
        return ranked.stream().map(s -> s.video().id()).toList();
    }

    @Test
    void highestScoreComesFirst() {
        var ranked = Ranker.rank(List.of(scored("low", 0.2, null), scored("high", 0.9, null), scored("mid", 0.5, null)), 10);

        assertThat(ids(ranked)).containsExactly("high", "mid", "low");
    }

    @Test
    void tiesGoToTheNewestVideoThenToTheIdAndUnknownDatesLast() {
        Instant old = Instant.parse("2020-01-01T00:00:00Z");
        Instant mid = Instant.parse("2022-01-01T00:00:00Z");
        Instant recent = Instant.parse("2024-01-01T00:00:00Z");

        var ranked = Ranker.rank(List.of(
                scored("zzz", 0.5, old),
                scored("nodate", 0.5, null),
                scored("bbb", 0.5, recent),
                scored("aaa", 0.5, recent),
                scored("top", 0.9, old),
                scored("mmm", 0.5, mid)), 10);

        assertThat(ids(ranked)).containsExactly("top", "aaa", "bbb", "mmm", "zzz", "nodate");
    }

    @Test
    void theOrderDoesNotDependOnTheInputOrder() {
        var items = new ArrayList<ScoredVideo>();
        for (int i = 0; i < 40; i++) {
            items.add(scored(String.format("v%02d", i), (i % 5) / 5.0, i % 3 == 0 ? null : Instant.ofEpochSecond(i % 4)));
        }
        var expected = ids(Ranker.rank(items, 50));

        Random random = new Random(3);
        for (int round = 0; round < 20; round++) {
            Collections.shuffle(items, random);
            assertThat(ids(Ranker.rank(items, 50))).isEqualTo(expected);
        }
    }

    @ParameterizedTest
    @CsvSource({"10, 10", "50, 50", "51, 50", "1000, 50", "1, 1", "0, 1", "-5, 1"})
    void theLimitIsClampedToOneToFifty(int limit, int expectedSize) {
        var items = new ArrayList<ScoredVideo>();
        for (int i = 0; i < 80; i++) {
            items.add(scored(String.format("v%02d", i), i / 100.0, null));
        }

        assertThat(Ranker.rank(items, limit)).hasSize(expectedSize);
    }

    @Test
    void fewerCandidatesThanTheLimitReturnsThemAll() {
        assertThat(Ranker.rank(List.of(scored("a", 0.5, null), scored("b", 0.4, null)), 10)).hasSize(2);
    }

    @Test
    void candidatesBelowTheMinimumScoreAreDroppedAndTheMinimumItselfIsKept() {
        var ranked = Ranker.rank(List.of(scored("above", 0.9, null), scored("at", 0.05, null), scored("below", 0.04, null)),
                10, 0.05);

        assertThat(ids(ranked)).containsExactly("above", "at");
    }

    @Test
    void withoutAMinimumEveryFiniteScoreIsRanked() {
        assertThat(Ranker.rank(List.of(scored("zero", 0.0, null), scored("one", 1.0, null)), 10)).hasSize(2);
    }

    @Test
    void notANumberAndInfiniteScoresAreNeverRanked() {
        var ranked = Ranker.rank(List.of(scored("nan", Double.NaN, null), scored("inf", Double.POSITIVE_INFINITY, null),
                scored("ok", 0.5, null)), 10);

        assertThat(ids(ranked)).containsExactly("ok");
    }

    @Test
    void missingEntriesAreSkipped() {
        var items = new ArrayList<ScoredVideo>();
        items.add(null);
        items.add(new ScoredVideo(null, 0.9, SIGNALS, 1.0));
        items.add(scored("ok", 0.5, null));

        assertThat(ids(Ranker.rank(items, 10))).containsExactly("ok");
    }

    @Test
    void nothingToRankGivesAnEmptyList() {
        assertThat(Ranker.rank(List.of(), 10)).isEmpty();
    }

    @Test
    void defaultsMatchTheSrs() {
        assertThat(Ranker.MAX_RESULTS).isEqualTo(50);
        assertThat(Ranker.DEFAULT_RESULTS).isEqualTo(10);
    }
}
