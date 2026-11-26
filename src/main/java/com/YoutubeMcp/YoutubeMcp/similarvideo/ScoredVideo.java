package com.YoutubeMcp.YoutubeMcp.similarvideo;

/**
 * A candidate video with its overall similarity to the source and the signals behind it.
 *
 * @param video the candidate
 * @param score weighted combination of the signals, between 0 and 1
 * @param signals the individual signals the score was built from
 */
public record ScoredVideo(VideoMetadata video, double score, SimilaritySignals signals) {
}
