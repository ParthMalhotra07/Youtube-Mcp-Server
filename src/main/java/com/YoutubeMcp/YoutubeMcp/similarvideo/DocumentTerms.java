package com.YoutubeMcp.YoutubeMcp.similarvideo;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Counts the words of a video's metadata, giving more weight to the fields that describe the
 * video best: a title word counts 3, a tag word 2 and a description word 1. Missing fields
 * contribute nothing.
 */
public final class DocumentTerms {

    static final double TITLE_BOOST = 3.0;
    static final double TAG_BOOST = 2.0;
    static final double DESCRIPTION_BOOST = 1.0;

    private DocumentTerms() {
    }

    /** Weighted word counts for one video. A video with no usable words gives an empty map. */
    public static Map<String, Double> weightedTerms(VideoMetadata video) {
        Map<String, Double> terms = titleAndTagTerms(video);
        add(terms, video.description(), DESCRIPTION_BOOST);
        return terms;
    }

    /**
     * Weighted word counts of the title and tags only, in order of first appearance (title words
     * first). Used to build the candidate search query, where the long description would add noise.
     */
    public static Map<String, Double> titleAndTagTerms(VideoMetadata video) {
        Objects.requireNonNull(video, "video");
        Map<String, Double> terms = new LinkedHashMap<>();
        add(terms, video.title(), TITLE_BOOST);
        List<String> tags = video.tags();
        if (tags != null) {
            for (String tag : tags) {
                add(terms, tag, TAG_BOOST);
            }
        }
        return terms;
    }

    private static void add(Map<String, Double> terms, String text, double boost) {
        for (String token : TextNormalizer.tokenize(text)) {
            terms.merge(token, boost, Double::sum);
        }
    }
}
