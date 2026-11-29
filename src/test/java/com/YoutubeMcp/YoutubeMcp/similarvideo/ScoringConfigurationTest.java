package com.YoutubeMcp.YoutubeMcp.similarvideo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/** Weights and the minimum score: checked in code and at startup, so a bad setting cannot slip in. */
class ScoringConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(SimilarVideoConfiguration.class)
            .withPropertyValues("youtube.api-key=test-key");

    private static String allMessages(Throwable failure) {
        StringBuilder text = new StringBuilder();
        for (Throwable t = failure; t != null; t = t.getCause()) {
            text.append(t.getMessage()).append(" | ");
        }
        return text.toString();
    }

    @Test
    void defaultWeightsSumToOne() {
        ScoringWeights w = ScoringWeights.DEFAULT;

        assertThat(w.text() + w.tags() + w.category() + w.channel() + w.duration() + w.recency()).isCloseTo(1.0,
                org.assertj.core.api.Assertions.within(1e-12));
    }

    @Test
    void defaultWeightsFollowTheSpecification() {
        assertThat(ScoringWeights.DEFAULT).isEqualTo(new ScoringWeights(0.60, 0.0, 0.15, 0.10, 0.10, 0.05));
    }

    @ParameterizedTest
    @CsvSource({
            "-0.1, 0.5, 0.2, 0.2, 0.2, 0.0",
            "1.5, 0.0, 0.0, 0.0, -0.5, 0.0",
            "0.5, 0.5, 0.5, 0.0, 0.0, 0.0",
            "0.2, 0.2, 0.2, 0.2, 0.0, 0.0",
            "0.6, 0.0, 0.15, 0.1, 0.2, -0.05",
            "NaN, 0.5, 0.5, 0.0, 0.0, 0.0",
            "Infinity, 0.0, 0.0, 0.0, 0.0, 0.0"
    })
    void invalidWeightsAreRejected(double text, double tags, double category, double channel, double duration,
            double recency) {
        assertThatThrownBy(() -> new ScoringWeights(text, tags, category, channel, duration, recency))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void theErrorNamesTheBadWeightOrTheSum() {
        assertThatThrownBy(() -> new ScoringWeights(0.6, -0.1, 0.2, 0.2, 0.1, 0.0)).hasMessageContaining("tags");
        assertThatThrownBy(() -> new ScoringWeights(0.6, 0.0, 0.15, 0.1, 0.2, -0.05)).hasMessageContaining("recency");
        assertThatThrownBy(() -> new ScoringWeights(0.5, 0.5, 0.5, 0.0, 0.0, 0.0)).hasMessageContaining("sum to 1.0");
    }

    @ParameterizedTest
    @CsvSource({"1.0, 0, 0, 0, 0, 0", "0.605, 0, 0.15, 0.1, 0.1, 0.05", "0.595, 0, 0.15, 0.1, 0.1, 0.05"})
    void validWeightsIncludingSmallRoundingAreAccepted(double text, double tags, double category, double channel,
            double duration, double recency) {
        assertThat(new ScoringWeights(text, tags, category, channel, duration, recency).text()).isEqualTo(text);
    }

    @Test
    void startsWithDefaultWeightsAndMinimumScore() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context.getBean(SimilarityScorer.class).weights()).isEqualTo(ScoringWeights.DEFAULT);
            assertThat(context.getBean(SimilarityProperties.class).minimumScore()).isEqualTo(0.05);
        });
    }

    @Test
    void startsWithCustomWeights() {
        runner.withPropertyValues("youtube.similarity.text-weight=0.70", "youtube.similarity.duration-weight=0.0",
                "youtube.similarity.minimum-score=0.2").run(context -> {
                    assertThat(context.getBean(SimilarityScorer.class).weights().text()).isEqualTo(0.70);
                    assertThat(context.getBean(SimilarityProperties.class).minimumScore()).isEqualTo(0.2);
                });
    }

    @Test
    void theRecencyWeightCanBeSet() {
        runner.withPropertyValues("youtube.similarity.recency-weight=0.0", "youtube.similarity.text-weight=0.65")
                .run(context -> assertThat(context.getBean(SimilarityScorer.class).weights().recency()).isZero());
    }

    @Test
    void weightsThatDoNotSumToOneStopStartup() {
        runner.withPropertyValues("youtube.similarity.text-weight=0.9").run(context -> {
            assertThat(context).hasFailed();
            assertThat(allMessages(context.getStartupFailure())).contains("weightSumValid");
        });
    }

    @Test
    void aNegativeWeightStopsStartupAndNamesTheSetting() {
        runner.withPropertyValues("youtube.similarity.tags-weight=-0.2", "youtube.similarity.text-weight=0.95")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(allMessages(context.getStartupFailure())).contains("tagsWeight");
                });
    }

    @ParameterizedTest
    @ValueSource(strings = {"1.5", "-0.1"})
    void aMinimumScoreOutsideZeroToOneStopsStartup(String minimumScore) {
        runner.withPropertyValues("youtube.similarity.minimum-score=" + minimumScore)
                .run(context -> assertThat(context).hasFailed());
    }
}
