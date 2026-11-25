package com.YoutubeMcp.YoutubeMcp.similarvideo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;

class CosineSimilarityTest {

    private static final double TOLERANCE = 1e-6;

    @Test
    void identicalVectorsScoreOne() {
        Map<String, Double> v = Map.of("pasta", 2.0, "recipe", 1.0);

        assertThat(CosineSimilarity.between(v, v)).isCloseTo(1.0, within(1e-12));
    }

    @Test
    void vectorsWithNoSharedWordScoreZero() {
        assertThat(CosineSimilarity.between(Map.of("pasta", 1.0), Map.of("guitar", 1.0))).isZero();
    }

    @Test
    void theScoreIsSymmetric() {
        Map<String, Double> a = Map.of("pasta", 1.0, "recipe", 2.0);
        Map<String, Double> b = Map.of("pasta", 3.0, "dinner", 1.0, "easy", 4.0);

        assertThat(CosineSimilarity.between(a, b)).isEqualTo(CosineSimilarity.between(b, a));
    }

    @Test
    void scalingAVectorDoesNotChangeTheScore() {
        Map<String, Double> a = Map.of("pasta", 1.0, "recipe", 2.0);
        Map<String, Double> doubled = Map.of("pasta", 2.0, "recipe", 4.0);

        assertThat(CosineSimilarity.between(a, doubled)).isCloseTo(1.0, within(1e-12));
    }

    @Test
    void worksWhenAWordIsInOnlyOneOfTheVectors() {
        // Regression: this used to throw a NullPointerException on the word missing from the other vector.
        Map<String, Double> a = Map.of("pasta", 1.0, "recipe", 1.0);
        Map<String, Double> b = Map.of("pasta", 1.0, "dinner", 1.0);

        assertThat(CosineSimilarity.between(a, b)).isBetween(0.0, 1.0);
    }

    @Test
    void handComputedExampleFromTheNotes() {
        TfIdfVectorizer vectorizer = TfIdfVectorizer.fit(List.of(
                Map.of("pasta", 1.0, "recipe", 1.0),
                Map.of("pasta", 1.0, "dinner", 1.0),
                Map.of("guitar", 1.0, "lesson", 1.0)));
        var a = vectorizer.vectorize(Map.of("pasta", 1.0, "recipe", 1.0));
        var b = vectorizer.vectorize(Map.of("pasta", 1.0, "dinner", 1.0));
        var c = vectorizer.vectorize(Map.of("guitar", 1.0, "lesson", 1.0));

        // idf(pasta)^2 / (idf(pasta)^2 + idf(recipe)^2) = 1.658 / 4.525
        assertThat(CosineSimilarity.between(a, b)).isCloseTo(0.366447, within(TOLERANCE));
        assertThat(CosineSimilarity.between(a, c)).isZero();
        assertThat(CosineSimilarity.between(a, a)).isCloseTo(1.0, within(1e-12));
    }

    @Test
    void sharingTheRarerWordScoresHigherThanSharingTheCommonOne() {
        TfIdfVectorizer vectorizer = TfIdfVectorizer.fit(List.of(
                Map.of("common", 1.0, "rare", 1.0),
                Map.of("common", 1.0, "x1", 1.0),
                Map.of("common", 1.0, "x2", 1.0),
                Map.of("rare", 1.0, "x3", 1.0)));
        var sharesRare = vectorizer.vectorize(Map.of("rare", 1.0, "y1", 1.0));
        var sharesCommon = vectorizer.vectorize(Map.of("common", 1.0, "y1", 1.0));
        var source = vectorizer.vectorize(Map.of("common", 1.0, "rare", 1.0));

        assertThat(CosineSimilarity.between(source, sharesRare))
                .isGreaterThan(CosineSimilarity.between(source, sharesCommon));
    }

    @Test
    void emptyOrMissingVectorsScoreZeroNotNaN() {
        Map<String, Double> v = Map.of("pasta", 1.0);

        assertThat(CosineSimilarity.between(Map.of(), v)).isZero();
        assertThat(CosineSimilarity.between(v, Map.of())).isZero();
        assertThat(CosineSimilarity.between(Map.of(), Map.of())).isZero();
        assertThat(CosineSimilarity.between(null, v)).isZero();
        assertThat(CosineSimilarity.between(v, null)).isZero();
    }

    @Test
    void zeroNaNAndOverflowingVectorsScoreZeroNotNaN() {
        Map<String, Double> v = Map.of("pasta", 1.0);

        assertThat(CosineSimilarity.between(Map.of("pasta", 0.0), Map.of("pasta", 0.0))).isZero();
        assertThat(CosineSimilarity.between(Map.of("pasta", Double.NaN), v)).isZero();
        assertThat(CosineSimilarity.between(Map.of("pasta", 1e200), Map.of("pasta", 1e200))).isBetween(0.0, 1.0);
    }

    @Test
    void roundingNeverPushesAPerfectMatchAboveOne() {
        Map<String, Double> v = Map.of("a", 0.1, "b", 0.2, "c", 0.3, "d", 0.7, "e", 0.9);

        assertThat(CosineSimilarity.between(v, v)).isLessThanOrEqualTo(1.0);
    }

    @Test
    void randomVectorsAlwaysScoreBetweenZeroAndOneAndSymmetrically() {
        Random random = new Random(42); // fixed seed: the test is repeatable
        String[] words = {"w0", "w1", "w2", "w3", "w4", "w5", "w6", "w7", "w8", "w9"};
        for (int i = 0; i < 500; i++) {
            Map<String, Double> a = randomVector(random, words);
            Map<String, Double> b = randomVector(random, words);

            double ab = CosineSimilarity.between(a, b);

            assertThat(ab).isBetween(0.0, 1.0);
            assertThat(ab).isEqualTo(CosineSimilarity.between(b, a));
        }
    }

    private static Map<String, Double> randomVector(Random random, String[] words) {
        Map<String, Double> vector = new HashMap<>();
        for (String word : words) {
            if (random.nextBoolean()) {
                vector.put(word, random.nextDouble() * 10 + 0.01);
            }
        }
        return vector;
    }
}
