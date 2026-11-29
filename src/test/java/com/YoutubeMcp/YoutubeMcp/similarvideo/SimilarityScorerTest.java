package com.YoutubeMcp.YoutubeMcp.similarvideo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SimilarityScorerTest {

    private static final double EXACT = 1e-12;
    private static final Duration FIVE_MIN = Duration.ofMinutes(5);

    private final SimilarityScorer scorer = new SimilarityScorer(ScoringWeights.DEFAULT);

    private static VideoMetadata video(String id, String title, List<String> tags, String category, String channel,
            Duration duration) {
        return new VideoMetadata(id, title, "", tags, category, channel, "Channel", Instant.EPOCH, duration, null);
    }

    private static VideoMetadata source(String title, List<String> tags, String category, String channel, Duration duration) {
        return video("srcVideo001", title, tags, category, channel, duration);
    }

    private ScoredVideo scoreOne(VideoMetadata source, VideoMetadata candidate) {
        return scorer.score(source, List.of(candidate)).get(0);
    }

    @Nested
    class TextSignal {

        @Test
        void identicalTextScoresOne() {
            var s = scoreOne(source("Pasta Carbonara", List.of(), null, null, null),
                    video("aaaaaaaaaaa", "Pasta Carbonara", List.of(), null, null, null));

            assertThat(s.signals().text()).isCloseTo(1.0, within(1e-9));
        }

        @Test
        void unrelatedTextScoresZero() {
            var s = scoreOne(source("Pasta Carbonara", List.of(), null, null, null),
                    video("aaaaaaaaaaa", "Guitar Lesson", List.of(), null, null, null));

            assertThat(s.signals().text()).isZero();
        }

        @Test
        void textIsAlwaysKnownEvenWhenTheCandidateHasNoWords() {
            var s = scoreOne(source("Pasta Carbonara", List.of(), "26", "C1", FIVE_MIN),
                    video("aaaaaaaaaaa", "", List.of(), "26", "C1", FIVE_MIN));

            assertThat(s.signals().text()).isZero();
            assertThat(s.score()).isLessThan(1.0); // same channel and category alone cannot make a perfect match
        }
    }

    @Nested
    class TagSignal {

        @Test
        void isSharedTagsOverAllDistinctTags() {
            var s = scoreOne(source("x", List.of("pasta", "italian"), null, null, null),
                    video("aaaaaaaaaaa", "y", List.of("pasta", "summer"), null, null, null));

            assertThat(s.signals().tags()).isCloseTo(1.0 / 3.0, within(EXACT));
        }

        @Test
        void ignoresCaseAndSurroundingSpaces() {
            var s = scoreOne(source("x", List.of("Pasta", " ITALIAN "), null, null, null),
                    video("aaaaaaaaaaa", "y", List.of("pasta", "italian"), null, null, null));

            assertThat(s.signals().tags()).isEqualTo(1.0);
        }

        @Test
        void isUnknownNotNaNWhenEitherVideoHasNoTags() {
            var bothEmpty = scoreOne(source("x", List.of(), null, null, null),
                    video("aaaaaaaaaaa", "x", List.of(), null, null, null));
            var oneEmpty = scoreOne(source("x", List.of("pasta"), null, null, null),
                    video("aaaaaaaaaaa", "x", List.of(), null, null, null));

            assertThat(bothEmpty.signals().tags()).isNull();
            assertThat(oneEmpty.signals().tags()).isNull();
            assertThat(bothEmpty.score()).isNotNaN();
        }

        @Test
        void blankAndMissingTagsAreIgnored() {
            var tags = new ArrayList<String>(Arrays.asList(null, " ", "pasta"));

            var s = scoreOne(source("x", List.of("pasta"), null, null, null), video("aaaaaaaaaaa", "y", tags, null, null, null));

            assertThat(s.signals().tags()).isEqualTo(1.0);
        }

        @Test
        void noSharedTagIsAKnownZero() {
            var s = scoreOne(source("x", List.of("pasta"), null, null, null),
                    video("aaaaaaaaaaa", "y", List.of("guitar"), null, null, null));

            assertThat(s.signals().tags()).isZero();
        }
    }

    @Nested
    class CategoryAndChannelSignals {

        @ParameterizedTest
        @CsvSource(nullValues = "null", value = {
                "26, 26, 1.0",
                "26, 10, 0.0",
                "26, null, null",
                "null, 26, null",
                "null, null, null",
                "' ', 26, null"
        })
        void categoryIsOneZeroOrUnknown(String sourceCategory, String candidateCategory, Double expected) {
            var s = scoreOne(source("x", List.of(), sourceCategory, null, null),
                    video("aaaaaaaaaaa", "x", List.of(), candidateCategory, null, null));

            assertThat(s.signals().category()).isEqualTo(expected);
        }

        @ParameterizedTest
        @CsvSource(nullValues = "null", value = {
                "C1, C1, 1.0",
                "C1, C2, 0.0",
                "C1, null, null",
                "null, null, null"
        })
        void channelIsOneZeroOrUnknown(String sourceChannel, String candidateChannel, Double expected) {
            var s = scoreOne(source("x", List.of(), null, sourceChannel, null),
                    video("aaaaaaaaaaa", "x", List.of(), null, candidateChannel, null));

            assertThat(s.signals().channel()).isEqualTo(expected);
        }
    }

    @Nested
    class DurationSignal {

        @ParameterizedTest
        @CsvSource({"300, 600, 0.5", "600, 300, 0.5", "600, 600, 1.0", "60, 3600, 0.016666666666666666"})
        void isShorterOverLonger(long a, long b, double expected) {
            assertThat(SimilarityScorer.durationCloseness(Duration.ofSeconds(a), Duration.ofSeconds(b)))
                    .isCloseTo(expected, within(EXACT));
        }

        @Test
        void unknownWhenEitherLengthIsMissingZeroOrNegative() {
            assertThat(SimilarityScorer.durationCloseness(null, FIVE_MIN)).isNull();
            assertThat(SimilarityScorer.durationCloseness(FIVE_MIN, null)).isNull();
            assertThat(SimilarityScorer.durationCloseness(Duration.ZERO, FIVE_MIN)).isNull(); // live stream
            assertThat(SimilarityScorer.durationCloseness(Duration.ofSeconds(-1), FIVE_MIN)).isNull();
        }
    }

    @Nested
    class CombinedScore {

        @Test
        void allSignalsKnownGivesThePlainWeightedSum() {
            var src = source("alpha beta", List.of("pasta", "italian"), "26", "C1", Duration.ofMinutes(10));
            var cand = video("aaaaaaaaaaa", "alpha gamma", List.of("pasta", "summer"), "26", "C2", FIVE_MIN);

            var s = scoreOne(src, cand);

            double expected = 0.55 * s.signals().text() + 0.20 / 3.0 + 0.10 * 1 + 0.10 * 0 + 0.05 * 0.5;
            assertThat(s.score()).isCloseTo(expected, within(EXACT));
            assertThat(s.coverage()).isCloseTo(1.0, within(EXACT));
        }

        @Test
        void unknownSignalsAreLeftOutAndTheRestRenormalised() {
            // tags unknown (candidate has none), duration unknown, category match, channel mismatch
            var src = source("alpha beta", List.of("x"), "26", "C1", FIVE_MIN);
            var cand = video("aaaaaaaaaaa", "alpha gamma", List.of(), "26", "C2", null);

            var s = scoreOne(src, cand);

            double expected = (0.55 * s.signals().text() + 0.10 * 1 + 0.10 * 0) / (0.55 + 0.10 + 0.10);
            assertThat(s.score()).isCloseTo(expected, within(EXACT));
            assertThat(s.coverage()).isCloseTo(0.75, within(EXACT));
        }

        @Test
        void taglessVideosWithIdenticalTextAndChannelScoreOne() {
            var s = scoreOne(source("pasta carbonara", List.of(), null, "C1", null),
                    video("aaaaaaaaaaa", "pasta carbonara", List.of(), null, "C1", null));

            assertThat(s.score()).isCloseTo(1.0, within(1e-9));
            assertThat(s.coverage()).isCloseTo(0.65, within(EXACT));
        }

        @Test
        void textOnlyScoreEqualsTheTextSignal() {
            var s = scoreOne(source("alpha beta", List.of(), null, null, null),
                    video("aaaaaaaaaaa", "alpha gamma", List.of(), null, null, null));

            assertThat(s.score()).isCloseTo(s.signals().text(), within(EXACT));
            assertThat(s.coverage()).isCloseTo(0.55, within(EXACT));
        }

        @Test
        void anUnknownSignalScoresBetweenAMatchAndAMismatch() {
            var src = source("alpha beta", List.of("x"), "26", "C1", FIVE_MIN);
            var match = video("aaaaaaaaaaa", "alpha gamma", List.of("x"), "26", "C2", FIVE_MIN);
            var unknown = video("bbbbbbbbbbb", "alpha gamma", List.of("x"), null, "C2", FIVE_MIN);
            var mismatch = video("ccccccccccc", "alpha gamma", List.of("x"), "10", "C2", FIVE_MIN);

            var s = scorer.score(src, List.of(match, unknown, mismatch));

            assertThat(s.get(0).score()).isGreaterThan(s.get(1).score());
            assertThat(s.get(1).score()).isGreaterThan(s.get(2).score());
        }

        @Test
        void withAllWeightOnUnknownSignalsTheScoreIsZeroNotNaN() {
            var scorerWithoutText = new SimilarityScorer(new ScoringWeights(0.0, 0.25, 0.25, 0.25, 0.25));

            var s = scorerWithoutText.score(source("x", List.of(), null, null, null),
                    List.of(video("aaaaaaaaaaa", "x", List.of(), null, null, null))).get(0);

            assertThat(s.score()).isZero();
            assertThat(s.coverage()).isZero();
        }

        @Test
        void customWeightsChangeTheScore() {
            var textOnly = new SimilarityScorer(new ScoringWeights(1.0, 0, 0, 0, 0));
            var src = source("alpha beta", List.of("x"), "26", "C1", FIVE_MIN);
            var cand = video("aaaaaaaaaaa", "alpha gamma", List.of("x"), "26", "C1", FIVE_MIN);

            var s = textOnly.score(src, List.of(cand)).get(0);

            assertThat(s.score()).isCloseTo(s.signals().text(), within(EXACT));
        }

        @Test
        void everyScoreAndCoverageIsBetweenZeroAndOne() {
            Random random = new Random(7);
            String[] words = {"pasta", "guitar", "lesson", "recipe", "easy", "music", "italian", "beginner"};
            var src = source("pasta recipe easy", List.of("pasta", "italian"), "26", "C1", FIVE_MIN);
            var candidates = new ArrayList<VideoMetadata>();
            for (int i = 0; i < 150; i++) {
                String title = words[random.nextInt(words.length)] + " " + words[random.nextInt(words.length)];
                List<String> tags = random.nextBoolean() ? List.of(words[random.nextInt(words.length)]) : List.of();
                String category = random.nextBoolean() ? "26" : (random.nextBoolean() ? "10" : null);
                String channel = random.nextBoolean() ? "C1" : null;
                Duration duration = random.nextBoolean() ? Duration.ofSeconds(1 + random.nextInt(3600)) : null;
                candidates.add(video(String.format("v%010d", i), title, tags, category, channel, duration));
            }

            assertThat(scorer.score(src, candidates)).allSatisfy(s -> {
                assertThat(s.score()).isBetween(0.0, 1.0);
                assertThat(s.coverage()).isBetween(0.0, 1.0);
            });
        }
    }

    @Nested
    class InputHandling {

        @Test
        void theSourceVideoAndMissingCandidatesAreSkipped() {
            var src = source("pasta", List.of(), null, null, null);
            var candidates = new ArrayList<VideoMetadata>();
            candidates.add(src);
            candidates.add(null);
            candidates.add(video("aaaaaaaaaaa", "pasta", List.of(), null, null, null));

            assertThat(scorer.score(src, candidates)).extracting(s -> s.video().id()).containsExactly("aaaaaaaaaaa");
        }

        @Test
        void atMostTwoHundredCandidatesAreScored() {
            var src = source("pasta", List.of(), null, null, null);
            var candidates = new ArrayList<VideoMetadata>();
            for (int i = 0; i < 500; i++) {
                candidates.add(video(String.format("v%010d", i), "pasta " + i, List.of(), null, null, null));
            }

            assertThat(scorer.score(src, candidates)).hasSize(SimilarityScorer.MAX_SCORED_CANDIDATES);
        }

        @Test
        void noCandidatesGivesNoScores() {
            assertThat(scorer.score(source("pasta", List.of(), null, null, null), List.of())).isEmpty();
        }

        @Test
        void eachResultKeepsItsOwnVideo() {
            var a = video("aaaaaaaaaaa", "pasta", List.of(), null, null, null);
            var b = video("bbbbbbbbbbb", "guitar", List.of(), null, null, null);

            assertThat(scorer.score(source("pasta", List.of(), null, null, null), List.of(a, b)))
                    .extracting(ScoredVideo::video).containsExactly(a, b);
        }

        @Test
        void weightsAreRequired() {
            assertThatThrownBy(() -> new SimilarityScorer(null)).isInstanceOf(NullPointerException.class);
        }
    }

    @Test
    void goldenRanking() {
        // A fixed set of videos must always come out in this order; a change here is a behaviour change.
        var src = source("Easy Pasta Carbonara Recipe", List.of("pasta", "carbonara", "italian"), "26", "Ckitchen",
                Duration.ofMinutes(8));
        var sameDish = video("aaaaaaaaaaa", "Creamy Carbonara Pasta", List.of("pasta", "carbonara"), "26", "Cother",
                Duration.ofMinutes(10));
        var sameChannel = video("bbbbbbbbbbb", "Quick Pasta Salad", List.of("pasta", "salad"), "26", "Ckitchen",
                Duration.ofMinutes(6));
        var otherFood = video("ccccccccccc", "Chicken Curry", List.of("curry", "indian"), "26", "Cother",
                Duration.ofMinutes(12));
        var unrelated = video("ddddddddddd", "Guitar Lesson", List.of("guitar"), "10", "Cmusic", Duration.ofMinutes(20));

        var ranked = Ranker.rank(scorer.score(src, List.of(unrelated, otherFood, sameChannel, sameDish)), 10,
                SimilarityProperties.DEFAULT_MINIMUM_SCORE);

        assertThat(ranked).extracting(s -> s.video().id())
                .containsExactly("aaaaaaaaaaa", "bbbbbbbbbbb", "ccccccccccc");
    }
}
