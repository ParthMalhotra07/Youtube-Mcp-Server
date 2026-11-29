package com.YoutubeMcp.YoutubeMcp.similarvideo;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Similarity settings from configuration ({@code youtube.similarity.*}). Any weight left out uses
 * the default from {@link ScoringWeights#DEFAULT}. Invalid values stop the application at startup
 * with a clear message instead of producing odd rankings later.
 *
 * @param minimumScore candidates scoring below this are not returned (SRS TBD-5); default
 *                     {@value #DEFAULT_MINIMUM_SCORE}
 */
@Validated
@ConfigurationProperties("youtube.similarity")
public record SimilarityProperties(
        @DecimalMin("0.0") @DecimalMax("1.0") Double textWeight,
        @DecimalMin("0.0") @DecimalMax("1.0") Double tagsWeight,
        @DecimalMin("0.0") @DecimalMax("1.0") Double categoryWeight,
        @DecimalMin("0.0") @DecimalMax("1.0") Double channelWeight,
        @DecimalMin("0.0") @DecimalMax("1.0") Double durationWeight,
        @DecimalMin("0.0") @DecimalMax("1.0") Double recencyWeight,
        @DecimalMin("0.0") @DecimalMax("1.0") Double minimumScore) {

    static final double DEFAULT_MINIMUM_SCORE = 0.05;

    public SimilarityProperties {
        ScoringWeights defaults = ScoringWeights.DEFAULT;
        textWeight = textWeight == null ? defaults.text() : textWeight;
        tagsWeight = tagsWeight == null ? defaults.tags() : tagsWeight;
        categoryWeight = categoryWeight == null ? defaults.category() : categoryWeight;
        channelWeight = channelWeight == null ? defaults.channel() : channelWeight;
        durationWeight = durationWeight == null ? defaults.duration() : durationWeight;
        recencyWeight = recencyWeight == null ? defaults.recency() : recencyWeight;
        minimumScore = minimumScore == null ? DEFAULT_MINIMUM_SCORE : minimumScore;
    }

    @AssertTrue(message = "youtube.similarity weights must sum to 1.0")
    public boolean isWeightSumValid() {
        double sum = textWeight + tagsWeight + categoryWeight + channelWeight + durationWeight + recencyWeight;
        return Math.abs(sum - 1.0) <= ScoringWeights.SUM_TOLERANCE;
    }

    public ScoringWeights toWeights() {
        return new ScoringWeights(textWeight, tagsWeight, categoryWeight, channelWeight, durationWeight, recencyWeight);
    }
}
