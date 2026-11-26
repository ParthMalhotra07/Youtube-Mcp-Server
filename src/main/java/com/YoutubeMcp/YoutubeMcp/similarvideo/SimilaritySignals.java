package com.YoutubeMcp.YoutubeMcp.similarvideo;

/**
 * The individual similarity signals between a source video and one candidate, each between 0 and 1,
 * kept next to the final score so a result can be explained.
 *
 * <p>A {@code null} signal means <em>unknown</em>: at least one of the two videos lacks the data
 * (no tags, no category, unknown length, unknown publish date). Unknown is neither a match nor a
 * mismatch (BR-05), so it is left out of the score instead of counting as 0.
 *
 * @param text TF-IDF cosine of title, tags and description; always known (0 when nothing to compare)
 * @param tags Jaccard overlap of the tag sets, or null if either video has no tags
 * @param category 1 if both videos are in the same category, 0 if not, null if either is unknown
 * @param channel 1 if both videos are from the same channel, 0 if not, null if either is unknown
 * @param duration shorter length / longer length, or null if either length is unknown or zero
 * @param recency 1 for a candidate published now, halving every year of age, or null if its
 *                publish date is unknown
 */
public record SimilaritySignals(double text, Double tags, Double category, Double channel, Double duration,
        Double recency) {
}
