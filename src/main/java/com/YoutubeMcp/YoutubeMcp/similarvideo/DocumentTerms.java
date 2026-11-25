package com.YoutubeMcp.YoutubeMcp.similarvideo;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Counts the words of a video's metadata, giving more weight to the fields that describe the
 * video best: a title word counts 3, a tag word 2 and a description word 1.
 */
public final class DocumentTerms {

    static final double TITLE_BOOST = 3.0;
    static final double TAG_BOOST = 2.0;
    static final double DESCRIPTION_BOOST = 1.0;

    private DocumentTerms() {
    }

    /** Weighted word counts for one video. */
    public static Map<String, Double> weightedTerms(VideoMetadata video) {
        Map<String, Double> terms = new LinkedHashMap<>();
        add(terms, video.title(), TITLE_BOOST);
        for (String tag : video.tags()) {
            add(terms, tag, TAG_BOOST);
        }
        add(terms, video.description(), DESCRIPTION_BOOST);
        return terms;
    }

    private static void add(Map<String, Double> terms, String text, double boost) {
        for (String token : TextNormalizer.tokenize(text)) {
            terms.merge(token, boost, Double::sum);
        }
    }
}
