package com.YoutubeMcp.YoutubeMcp.similarvideo;

import java.util.List;

/**
 * What the similar-videos tool returns: the source video, the ranked similar videos, and how they
 * were found.
 *
 * @param source the video the user asked about
 * @param items similar videos, most similar first
 * @param method how similarity was computed
 * @param disclaimer plain-language note on what the results are and are not (BR-04)
 * @param notices anything the user should know about this particular result (for example, no
 *                candidates found, or some candidates were unavailable)
 */
public record SimilarVideoResult(
        SourceVideo source,
        List<SimilarVideo> items,
        String method,
        String disclaimer,
        List<String> notices) {

    /** The source video, summarised. */
    public record SourceVideo(String videoId, String title, String channelTitle, String url) {
    }

    /**
     * One similar video.
     *
     * @param rank 1 for the most similar
     * @param duration ISO-8601 length, for example {@code PT5M30S}
     * @param durationText the same length for people, for example {@code 05:30}
     * @param similarityScore 0 to 1, rounded to three decimals
     * @param coverage share of the scoring weight that came from known signals, 0 to 1
     */
    public record SimilarVideo(
            int rank,
            String videoId,
            String title,
            String channelTitle,
            String url,
            String duration,
            String durationText,
            double similarityScore,
            double coverage) {
    }
}
