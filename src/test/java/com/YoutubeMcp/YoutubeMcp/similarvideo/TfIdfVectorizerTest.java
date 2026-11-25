package com.YoutubeMcp.YoutubeMcp.similarvideo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * The expected numbers are worked out by hand from {@code idf(t) = ln((1 + N) / (1 + df)) + 1}
 * (see the "tf-idf-and-cosine-similarity" note), not copied from the code's output.
 */
class TfIdfVectorizerTest {

    private static final double TOLERANCE = 1e-6;

    /** A = {pasta, recipe}, B = {pasta, dinner}, C = {guitar, lesson}: N = 3. */
    private static final List<Map<String, Double>> CORPUS = List.of(
            Map.of("pasta", 1.0, "recipe", 1.0),
            Map.of("pasta", 1.0, "dinner", 1.0),
            Map.of("guitar", 1.0, "lesson", 1.0));

    @Test
    void idfOfAWordInTwoOfThreeVideosIsLnFourThirdsPlusOne() {
        assertThat(TfIdfVectorizer.fit(CORPUS).idf("pasta")).isCloseTo(1.287682, within(TOLERANCE));
    }

    @Test
    void idfOfAWordInOneOfThreeVideosIsLnTwoPlusOne() {
        assertThat(TfIdfVectorizer.fit(CORPUS).idf("recipe")).isCloseTo(1.693147, within(TOLERANCE));
    }

    @Test
    void idfOfAWordInEveryVideoIsExactlyOne() {
        var corpus = List.of(Map.of("pasta", 1.0), Map.of("pasta", 2.0), Map.of("pasta", 5.0));

        assertThat(TfIdfVectorizer.fit(corpus).idf("pasta")).isEqualTo(1.0);
    }

    @Test
    void rarerWordsGetHigherIdf() {
        TfIdfVectorizer vectorizer = TfIdfVectorizer.fit(CORPUS);

        assertThat(vectorizer.idf("recipe")).isGreaterThan(vectorizer.idf("pasta"));
    }

    @Test
    void idfDoesNotDependOnHowManyTimesAWordAppearsInAVideo() {
        var corpus = List.of(Map.of("pasta", 100.0), Map.of("guitar", 1.0));

        assertThat(TfIdfVectorizer.fit(corpus).idf("pasta")).isCloseTo(Math.log(3.0 / 2.0) + 1.0, within(TOLERANCE));
    }

    @Test
    void weightIsTheBoostedCountTimesIdf() {
        TfIdfVectorizer vectorizer = TfIdfVectorizer.fit(CORPUS);

        var vector = vectorizer.vectorize(Map.of("pasta", 9.0, "recipe", 2.0));

        assertThat(vector.get("pasta")).isCloseTo(9.0 * 1.287682, within(TOLERANCE));
        assertThat(vector.get("recipe")).isCloseTo(2.0 * 1.693147, within(TOLERANCE));
    }

    @Test
    void theVectorOnlyHasEntriesForWordsTheVideoContains() {
        var vector = TfIdfVectorizer.fit(CORPUS).vectorize(Map.of("pasta", 1.0));

        assertThat(vector).containsOnlyKeys("pasta");
    }

    @Test
    void aSingleVideoCorpusGivesEveryWordIdfOne() {
        TfIdfVectorizer vectorizer = TfIdfVectorizer.fit(List.of(Map.of("pasta", 2.0, "recipe", 1.0)));

        assertThat(vectorizer.idf("pasta")).isEqualTo(1.0);
        assertThat(vectorizer.vectorize(Map.of("pasta", 2.0))).containsEntry("pasta", 2.0);
    }

    @Test
    void anEmptyOrMissingCorpusDoesNotFail() {
        assertThat(TfIdfVectorizer.fit(List.of()).idf("anything")).isEqualTo(1.0);
        assertThat(TfIdfVectorizer.fit(null).idf("anything")).isEqualTo(1.0);
    }

    @Test
    void aWordTheCorpusNeverSawGetsTheHighestIdfInsteadOfFailing() {
        TfIdfVectorizer vectorizer = TfIdfVectorizer.fit(CORPUS);

        // document frequency 0: ln((1 + 3) / (1 + 0)) + 1
        assertThat(vectorizer.idf("unseen")).isCloseTo(Math.log(4.0) + 1.0, within(TOLERANCE));
        assertThat(vectorizer.idf("unseen")).isGreaterThan(vectorizer.idf("recipe"));
        assertThat(vectorizer.vectorize(Map.of("unseen", 1.0))).containsKey("unseen");
    }

    @Test
    void aNullDocumentInTheCorpusCountsAsADocumentWithNoWords() {
        List<Map<String, Double>> corpus = new ArrayList<>();
        corpus.add(null);
        corpus.add(Map.of("pasta", 1.0));

        assertThat(TfIdfVectorizer.fit(corpus).idf("pasta")).isCloseTo(Math.log(3.0 / 2.0) + 1.0, within(TOLERANCE));
    }

    @Test
    void missingZeroNegativeAndNonFiniteWeightsAreIgnored() {
        Map<String, Double> weights = new HashMap<>();
        weights.put("missing", null);
        weights.put("nan", Double.NaN);
        weights.put("infinite", Double.POSITIVE_INFINITY);
        weights.put("negative", -1.0);
        weights.put("zero", 0.0);
        weights.put("good", 1.0);

        assertThat(TfIdfVectorizer.fit(CORPUS).vectorize(weights)).containsOnlyKeys("good");
    }

    @Test
    void aNullOrEmptyDocumentGivesAnEmptyVector() {
        TfIdfVectorizer vectorizer = TfIdfVectorizer.fit(CORPUS);

        assertThat(vectorizer.vectorize(null)).isEmpty();
        assertThat(vectorizer.vectorize(Map.of())).isEmpty();
    }

    @Test
    void idfIsAlwaysPositiveEvenWhenEveryVideoHasTheWord() {
        var corpus = new ArrayList<Map<String, Double>>();
        for (int i = 0; i < 50; i++) {
            corpus.add(Map.of("common", 1.0));
        }

        assertThat(TfIdfVectorizer.fit(corpus).idf("common")).isGreaterThan(0.0);
    }
}
