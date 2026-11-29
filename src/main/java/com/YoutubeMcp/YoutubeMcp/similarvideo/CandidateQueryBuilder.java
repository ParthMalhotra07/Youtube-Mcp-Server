package com.YoutubeMcp.YoutubeMcp.similarvideo;

import java.text.Normalizer;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Builds the search text used to find candidate videos. YouTube has no related-videos
 * endpoint, so candidates come from a search on the source video's title terms and tags.
 * A missing title or tags simply contribute nothing.
 *
 * <p>Title words come from {@link TextNormalizer}, the same tokenizer the scorer uses, so search and
 * scoring agree on what a word is (Unicode normalisation, links removed, joiners kept inside Hindi and
 * Persian words). A few extra words that say nothing about a video's topic are also skipped.
 */
public final class CandidateQueryBuilder {

    static final int MAX_TITLE_TERMS = 4;
    static final int MAX_TAGS = 5;

    /** Common in titles but useless for finding similar videos; English filler words are already removed. */
    private static final Set<String> QUERY_STOP_WORDS = Set.of("official", "video", "new");

    private CandidateQueryBuilder() {
    }

    public static String build(VideoMetadata source) {
        Set<String> terms = new LinkedHashSet<>();

        int titleTerms = 0;
        for (String word : TextNormalizer.tokenize(source.title())) {
            if (titleTerms == MAX_TITLE_TERMS) {
                break;
            }
            if (!QUERY_STOP_WORDS.contains(word) && terms.add(word)) {
                titleTerms++;
            }
        }

        int tagTerms = 0;
        List<String> tags = source.tags() == null ? List.of() : source.tags();
        for (String tag : tags) {
            if (tagTerms == MAX_TAGS) {
                break;
            }
            String value = tag == null ? "" : Normalizer.normalize(tag, Normalizer.Form.NFKC).strip().toLowerCase(Locale.ROOT);
            if (!value.isEmpty() && terms.add(value)) {
                tagTerms++;
            }
        }

        return String.join(" ", terms);
    }
}
