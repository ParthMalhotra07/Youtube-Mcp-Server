package com.YoutubeMcp.YoutubeMcp.similarvideo;

/**
 * The individual similarity signals between a source video and one candidate, each between 0 and 1.
 * Kept next to the final score so a result can be explained.
 *
 * @param text TF-IDF cosine of title, tags and description
 * @param tags Jaccard overlap of the tag sets (shared tags / all distinct tags)
 * @param category 1 if both videos are in the same category, else 0
 * @param channel 1 if both videos are from the same channel, else 0
 * @param duration shorter length / longer length (1 when equal)
 */
public record SimilaritySignals(double text, double tags, double category, double channel, double duration) {
}
