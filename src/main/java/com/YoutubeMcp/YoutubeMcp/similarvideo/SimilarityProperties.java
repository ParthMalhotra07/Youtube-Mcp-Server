package com.YoutubeMcp.YoutubeMcp.similarvideo;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Similarity weights from configuration ({@code youtube.similarity.*-weight}). Any weight left out
 * uses the default from {@link ScoringWeights#DEFAULT}. Invalid values stop the application at
 * startup with a clear message instead of producing odd rankings later.
 */
@Validated
@ConfigurationProperties("youtube.similarity")
public record SimilarityProperties(
        @DecimalMin("0.0") @DecimalMax("1.0") Double textWeight,
        @DecimalMin("0.0") @DecimalMax("1.0") Double tagsWeight,
        @DecimalMin("0.0") @DecimalMax("1.0") Double categoryWeight,
        @DecimalMin("0.0") @DecimalMax("1.0") Double channelWeight,
        @DecimalMin("0.0") @DecimalMax("1.0") Double durationWeight) {

    public SimilarityProperties {
        ScoringWeights defaults = ScoringWeights.DEFAULT;
        textWeight = textWeight == null ? defaults.text() : textWeight;
        tagsWeight = tagsWeight == null ? defaults.tags() : tagsWeight;
        categoryWeight = categoryWeight == null ? defaults.category() : categoryWeight;
        channelWeight = channelWeight == null ? defaults.channel() : channelWeight;
        durationWeight = durationWeight == null ? defaults.duration() : durationWeight;
    }

    @AssertTrue(message = "youtube.similarity weights must sum to 1.0")
    public boolean isWeightSumValid() {
        double sum = textWeight + tagsWeight + categoryWeight + channelWeight + durationWeight;
        return Math.abs(sum - 1.0) <= ScoringWeights.SUM_TOLERANCE;
    }

    public ScoringWeights toWeights() {
        return new ScoringWeights(textWeight, tagsWeight, categoryWeight, channelWeight, durationWeight);
    }
}
