package com.YoutubeMcp.YoutubeMcp.similarchannel;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ChannelSimilarityScorerTest {

    private static ChannelMetadata channel(String id, String title, String desc,
                                           List<String> topics, String country, String lang) {
        return new ChannelMetadata(id, title, desc, topics, country, lang, null, null);
    }

    @Test
    void excludesSeedAndDeduplicatesCandidates() {
        var seed = channel("UCseed000000000000000001", "Machine Learning", "ML content",
                List.of("Technology"), "US", "en");
        var dupSeed = channel("UCseed000000000000000001", "Machine Learning", "ML content",
                List.of("Technology"), "US", "en");
        var other1 = channel("UCcand000000000000000002", "AI Research", "Deep learning research",
                List.of("Technology"), "US", "en");
        var otherDup = channel("UCcand000000000000000002", "AI Research", "Deep learning research",
                List.of("Technology"), "US", "en");

        var scored = ChannelSimilarityScorer.score(seed, List.of(dupSeed, other1, otherDup));
        assertThat(scored).hasSize(1);
        assertThat(scored.get(0).channel().id()).isEqualTo(other1.id());
    }

    @Test
    void ranksMoreSimilarChannelHigher() {
        var seed = channel("UCseed000000000000000001", "Machine Learning Tutorials", "Deep dive into ML and AI",
                List.of("https://en.wikipedia.org/wiki/Technology"), "US", "en");
        var relevant = channel("UCrel0000000000000000001", "AI and Machine Learning", "Practical AI and machine learning content",
                List.of("https://en.wikipedia.org/wiki/Technology"), "US", "en");
        var irrelevant = channel("UCirr0000000000000000001", "Cooking Channel", "Recipes from around the world",
                List.of("https://en.wikipedia.org/wiki/Food"), "MX", "es");

        var ranked = ChannelSimilarityScorer.rank(ChannelSimilarityScorer.score(seed, List.of(relevant, irrelevant)), 10);

        assertThat(ranked).hasSize(2);
        assertThat(ranked.get(0).channel().id()).isEqualTo("UCrel0000000000000000001");
        assertThat(ranked.get(0).score()).isGreaterThan(ranked.get(1).score());
        assertThat(ranked.get(0).score()).isBetween(0.0, 1.0);
        assertThat(ranked.get(0).coverage()).isEqualTo(1.0);
    }

    @Test
    void handlesSparseMetadataAndRenormalizesCoverage() {
        var seed = channel("UCseed000000000000000001", "Tech Channel", null, null, null, null);
        var candidate = channel("UCcand000000000000000001", "AI Tech Channel", null, null, null, null);

        var scored = ChannelSimilarityScorer.score(seed, List.of(candidate));
        assertThat(scored).hasSize(1);
        assertThat(scored.get(0).score()).isFinite().isBetween(0.0, 1.0);
        assertThat(scored.get(0).coverage()).isEqualTo(0.55);
    }

    @Test
    void duplicateTopicsNeverPushScoreAboveOne() {
        var seed = channel("UCseed000000000000000001", "Tech", "Tech",
                List.of("Technology", "Technology"), "US", "en");
        var cand = channel("UCcand000000000000000001", "Tech", "Tech",
                List.of("Technology"), "US", "en");

        var scored = ChannelSimilarityScorer.score(seed, List.of(cand));
        assertThat(scored.get(0).score()).isBetween(0.0, 1.0);
    }

    @Test
    void breaksTiesDeterministicallyByChannelId() {
        var seed = channel("UCseed000000000000000001", "Topic", "Description", List.of(), null, null);
        var a = channel("UCaaa0000000000000000001", "Topic", "Description", List.of(), null, null);
        var b = channel("UCbbb0000000000000000001", "Topic", "Description", List.of(), null, null);

        var ranked1 = ChannelSimilarityScorer.rank(ChannelSimilarityScorer.score(seed, List.of(b, a)), 10);
        var ranked2 = ChannelSimilarityScorer.rank(ChannelSimilarityScorer.score(seed, List.of(a, b)), 10);

        assertThat(ranked1).extracting(s -> s.channel().id())
                .containsExactly("UCaaa0000000000000000001", "UCbbb0000000000000000001")
                .isEqualTo(ranked2.stream().map(s -> s.channel().id()).toList());
    }

    @Test
    void rankLimitIsRespected() {
        var seed = channel("UCseed000000000000000001", "Seed", "Seed description", List.of(), null, null);
        var candidates = new ArrayList<ChannelMetadata>();
        for (int i = 1; i <= 20; i++) {
            candidates.add(channel(String.format("UCc%021d", i), "Channel " + i, "Description " + i,
                    List.of(), null, null));
        }
        var ranked = ChannelSimilarityScorer.rank(ChannelSimilarityScorer.score(seed, candidates), 5);
        assertThat(ranked).hasSize(5);
    }
}
