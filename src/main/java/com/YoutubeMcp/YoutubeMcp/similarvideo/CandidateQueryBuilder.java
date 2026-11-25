package com.YoutubeMcp.YoutubeMcp.similarvideo;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Builds the search text used to find candidate videos. YouTube has no related-videos
 * endpoint, so candidates come from a search on the source video's title terms and tags.
 * A missing title or tags simply contribute nothing.
 */
public final class CandidateQueryBuilder {

    static final int MAX_TITLE_TERMS = 4;
    static final int MAX_TAGS = 5;

    /**
     * Anything that is not a letter, a combining mark or a digit. Marks must stay inside a word:
     * in Hindi, Thai and many other scripts vowel signs are marks, so splitting on them cuts
     * words into single letters.
     */
    private static final String WORD_SEPARATOR = "[^\\p{L}\\p{M}\\p{N}]+";

    private static final Set<String> STOP_WORDS = Set.of(
            "the", "a", "an", "and", "or", "of", "to", "in", "on", "for", "with", "from", "by", "at",
            "is", "how", "official", "video", "new");

    private CandidateQueryBuilder() {
    }

    public static String build(VideoMetadata source) {
        Set<String> terms = new LinkedHashSet<>();

        int titleTerms = 0;
        String title = source.title() == null ? "" : source.title();
        for (String word : title.toLowerCase(Locale.ROOT).split(WORD_SEPARATOR)) {
            if (titleTerms == MAX_TITLE_TERMS) {
                break;
            }
            if (word.length() >= 2 && !STOP_WORDS.contains(word) && terms.add(word)) {
                titleTerms++;
            }
        }

        int tagTerms = 0;
        List<String> tags = source.tags() == null ? List.of() : source.tags();
        for (String tag : tags) {
            if (tagTerms == MAX_TAGS) {
                break;
            }
            String value = tag == null ? "" : tag.trim().toLowerCase(Locale.ROOT);
            if (!value.isEmpty() && terms.add(value)) {
                tagTerms++;
            }
        }

        return String.join(" ", terms);
    }
}
