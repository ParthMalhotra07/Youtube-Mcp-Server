package com.YoutubeMcp.YoutubeMcp.similarvideo;

/**
 * A candidate video with its overall similarity to the source and the signals behind it.
 *
 * @param video the candidate
 * @param score weighted combination of the known signals, renormalised over their weights, between 0 and 1
 * @param signals the individual signals the score was built from (null = unknown, left out)
 * @param coverage share of the total weight that came from known signals, between 0 and 1: a score
 *                 with coverage 0.60 rests on the text alone, one with coverage 1.0 on every signal
 */
public record ScoredVideo(VideoMetadata video, double score, SimilaritySignals signals, double coverage) {
}
