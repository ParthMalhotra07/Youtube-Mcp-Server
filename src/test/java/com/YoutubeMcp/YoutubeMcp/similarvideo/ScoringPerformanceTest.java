package com.YoutubeMcp.YoutubeMcp.similarvideo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTimeout;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * NFR-P01: scoring 100 candidates must take under 2 seconds. Uses realistic worst-case sizes (long
 * titles, 30 tags, 5,000-character descriptions). The limit is generous for a normal machine; if it
 * ever fails on a slow CI runner, check the machine before the code.
 */
class ScoringPerformanceTest {

    private static final Duration LIMIT = Duration.ofSeconds(2);

    private static VideoMetadata source;
    private static List<VideoMetadata> hundred;
    private static List<VideoMetadata> twoHundred;

    @BeforeAll
    static void buildData() {
        source = video("srcVideo001", 0);
        hundred = candidates(100);
        twoHundred = candidates(200);
        // warm up the JIT so the timed run measures scoring, not class loading
        new SimilarityScorer(ScoringWeights.DEFAULT).score(source, hundred);
    }

    private static List<VideoMetadata> candidates(int count) {
        List<VideoMetadata> list = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            list.add(video(String.format("v%010d", i), i));
        }
        return list;
    }

    private static VideoMetadata video(String id, int seed) {
        StringBuilder description = new StringBuilder();
        int word = seed;
        while (description.length() < MetadataSanitizer.MAX_DESCRIPTION_LENGTH - 20) {
            description.append("word").append(word++ % 400).append(' ');
        }
        List<String> tags = new ArrayList<>();
        for (int t = 0; t < 30; t++) {
            tags.add("tag" + ((seed + t) % 90));
        }
        String title = "Video number " + seed + " about pasta and cooking and music and travel tips";
        return new VideoMetadata(id, title, description.toString(), tags, String.valueOf(seed % 30),
                "C" + (seed % 7), "Channel", Instant.EPOCH, Duration.ofSeconds(60L + seed), "en");
    }

    @Test
    void scoresAndRanksOneHundredLargeCandidatesWithinTwoSeconds() {
        SimilarityScorer scorer = new SimilarityScorer(ScoringWeights.DEFAULT);

        List<ScoredVideo> ranked = assertTimeout(LIMIT,
                () -> Ranker.rank(scorer.score(source, hundred), Ranker.MAX_RESULTS));

        assertThat(ranked).hasSize(Ranker.MAX_RESULTS);
    }

    @Test
    void theWorstCaseOfTwoHundredCandidatesAlsoFitsTheLimit() {
        SimilarityScorer scorer = new SimilarityScorer(ScoringWeights.DEFAULT);

        List<ScoredVideo> scored = assertTimeout(LIMIT, () -> scorer.score(source, twoHundred));

        assertThat(scored).hasSize(SimilarityScorer.MAX_SCORED_CANDIDATES);
    }
}
