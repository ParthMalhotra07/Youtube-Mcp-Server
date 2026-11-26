package com.YoutubeMcp.YoutubeMcp.similarvideo;

/**
 * How much each similarity signal counts in the final score. The defaults are a starting point
 * (the SRS leaves the weights open, TBD-5) and sum to 1.0; tuning is recorded in ADR-003.
 *
 * @param text TF-IDF cosine of title, tags and description
 * @param tags overlap of the two tag sets
 * @param category both videos in the same YouTube category
 * @param channel both videos from the same channel
 * @param duration how close the two lengths are
 */
public record ScoringWeights(double text, double tags, double category, double channel, double duration) {

    public static final ScoringWeights DEFAULT = new ScoringWeights(0.55, 0.20, 0.10, 0.10, 0.05);
}
