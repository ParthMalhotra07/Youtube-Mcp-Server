package com.YoutubeMcp.YoutubeMcp.similarvideo;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** The whole text pipeline together: normalise, weight, fit TF-IDF, compare with cosine. */
class TextSimilarityPipelineTest {

    private static VideoMetadata video(String id, String title, String description, List<String> tags) {
        return new VideoMetadata(id, title, description, tags, null, null, null, Instant.EPOCH, null, null);
    }

    /** Scores each candidate against the source, fitting TF-IDF on source plus candidates. */
    private static List<Double> scores(VideoMetadata source, List<VideoMetadata> candidates) {
        List<Map<String, Double>> corpus = new ArrayList<>();
        corpus.add(DocumentTerms.weightedTerms(source));
        candidates.forEach(c -> corpus.add(DocumentTerms.weightedTerms(c)));
        TfIdfVectorizer vectorizer = TfIdfVectorizer.fit(corpus);

        var sourceVector = vectorizer.vectorize(corpus.get(0));
        List<Double> scores = new ArrayList<>();
        for (int i = 1; i < corpus.size(); i++) {
            scores.add(CosineSimilarity.between(sourceVector, vectorizer.vectorize(corpus.get(i))));
        }
        return scores;
    }

    private final VideoMetadata source = video("srcVideo0001", "Easy Pasta Carbonara Recipe",
            "How to make carbonara with eggs and cheese.", List.of("pasta", "italian", "carbonara"));

    @Test
    void aVideoOnTheSameTopicScoresHigherThanOneOnAnotherTopic() {
        var similar = video("aaaaaaaaaaa", "Classic Carbonara Pasta", "Italian carbonara with eggs.", List.of("pasta", "recipe"));
        var unrelated = video("bbbbbbbbbbb", "Guitar Lesson for Beginners", "Learn three chords today.", List.of("guitar", "music"));

        List<Double> result = scores(source, List.of(similar, unrelated));

        assertThat(result.get(0)).isGreaterThan(0.2);
        assertThat(result.get(1)).isZero();
    }

    @Test
    void moreSharedWordsMeansAHigherScore() {
        var close = video("aaaaaaaaaaa", "Easy Pasta Carbonara", "Carbonara with eggs and cheese.", List.of("pasta", "italian", "carbonara"));
        var partial = video("bbbbbbbbbbb", "Pasta Salad", "Cold salad.", List.of("pasta", "summer"));
        var none = video("ccccccccccc", "Guitar Lesson", "Chords.", List.of("guitar"));

        List<Double> result = scores(source, List.of(close, partial, none));

        assertThat(result.get(0)).isGreaterThan(result.get(1));
        assertThat(result.get(1)).isGreaterThan(result.get(2));
    }

    @Test
    void theSameVideoScoresOneAgainstItself() {
        assertThat(scores(source, List.of(source)).get(0)).isBetween(0.999999, 1.0);
    }

    @Test
    void aVideoWithNoUsableTextScoresZeroNotNaN() {
        var empty = video("aaaaaaaaaaa", "", "", List.of());
        var fillerOnly = video("bbbbbbbbbbb", "the and of", "to a", List.of());

        assertThat(scores(source, List.of(empty, fillerOnly))).containsExactly(0.0, 0.0);
    }

    @Test
    void ifTheSourceHasNoUsableTextEveryScoreIsZero() {
        var emptySource = video("srcVideo0001", "", "", List.of());
        var other = video("aaaaaaaaaaa", "Easy Pasta", "d", List.of("pasta"));

        assertThat(scores(emptySource, List.of(other))).containsExactly(0.0);
    }

    @Test
    void aTitleMatchBeatsADescriptionOnlyMatch() {
        var inTitle = video("aaaaaaaaaaa", "Carbonara", "", List.of());
        var inDescription = video("bbbbbbbbbbb", "Dinner", "carbonara", List.of());
        var src = video("srcVideo0001", "Carbonara", "", List.of());

        List<Double> result = scores(src, List.of(inTitle, inDescription));

        assertThat(result.get(0)).isGreaterThan(result.get(1));
    }

    @Test
    void worksOnNonLatinTextWithoutAnySharedLatinWords() {
        var src = video("srcVideo0001", "पास्ता रेसिपी", "", List.of());
        var same = video("aaaaaaaaaaa", "पास्ता तरीका", "", List.of());
        var other = video("bbbbbbbbbbb", "गिटार सीखें", "", List.of());

        List<Double> result = scores(src, List.of(same, other));

        assertThat(result.get(0)).isGreaterThan(0.0);
        assertThat(result.get(1)).isZero();
    }

    @Test
    void scoresAreAlwaysBetweenZeroAndOne() {
        var candidates = new ArrayList<VideoMetadata>();
        for (int i = 0; i < 100; i++) {
            candidates.add(video(String.format("v%010d", i), "pasta word" + (i % 7) + " video" + i,
                    "description number " + i + " carbonara", List.of("tag" + (i % 5), "pasta")));
        }

        assertThat(scores(source, candidates)).allSatisfy(score -> assertThat(score).isBetween(0.0, 1.0));
    }

    @Test
    void theScoresDoNotDependOnTheOrderOfTheCandidates() {
        var a = video("aaaaaaaaaaa", "Classic Carbonara Pasta", "d", List.of("pasta"));
        var b = video("bbbbbbbbbbb", "Pasta Salad", "d", List.of("pasta", "summer"));

        List<Double> forward = scores(source, List.of(a, b));
        List<Double> backward = scores(source, List.of(b, a));

        assertThat(forward.get(0)).isEqualTo(backward.get(1));
        assertThat(forward.get(1)).isEqualTo(backward.get(0));
    }
}
