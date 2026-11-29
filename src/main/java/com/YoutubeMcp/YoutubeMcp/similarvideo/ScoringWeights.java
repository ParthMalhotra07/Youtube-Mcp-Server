package com.YoutubeMcp.YoutubeMcp.similarvideo;

/**
 * How much each similarity signal counts in the final score. The defaults follow the feature
 * specification: 0.6 text, 0.15 category, 0.1 channel, 0.1 duration and 0.05 recency. Tag overlap
 * stays available as a separate signal but is weighted 0 by default, because tags already feed the
 * text signal. The choice is recorded in ADR 0005.
 *
 * <p>Every weight must be a finite number from 0 to 1, and together they must sum to 1 (within
 * {@value #SUM_TOLERANCE}), so a perfect match always scores 1 and no signal can dominate by
 * accident or be made negative.
 *
 * @param text TF-IDF cosine of title, tags and description
 * @param tags overlap of the two tag sets
 * @param category both videos in the same YouTube category
 * @param channel both videos from the same channel
 * @param duration how close the two lengths are
 * @param recency how recently the candidate was published
 */
public record ScoringWeights(double text, double tags, double category, double channel, double duration,
        double recency) {

    static final double SUM_TOLERANCE = 0.01;

    public static final ScoringWeights DEFAULT = new ScoringWeights(0.60, 0.0, 0.15, 0.10, 0.10, 0.05);

    public ScoringWeights {
        requireWeight("text", text);
        requireWeight("tags", tags);
        requireWeight("category", category);
        requireWeight("channel", channel);
        requireWeight("duration", duration);
        requireWeight("recency", recency);
        double sum = text + tags + category + channel + duration + recency;
        if (Math.abs(sum - 1.0) > SUM_TOLERANCE) {
            throw new IllegalArgumentException("Similarity weights must sum to 1.0 but sum to " + sum);
        }
    }

    private static void requireWeight(String name, double value) {
        if (!Double.isFinite(value) || value < 0.0 || value > 1.0) {
            throw new IllegalArgumentException("Similarity weight '" + name + "' must be between 0 and 1 but is " + value);
        }
    }
}
