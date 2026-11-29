package com.YoutubeMcp.YoutubeMcp.similarvideo;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Builds the search text used to find candidate videos. YouTube has no related-videos endpoint, so
 * candidates come from a search on the source video's most important terms: the top
 * {@value #MAX_QUERY_TERMS} TF-IDF terms of its title and tags. A missing title or tags simply
 * contribute nothing.
 *
 * <p>Terms are weighted with {@link DocumentTerms} (a title word counts 3, a tag word 2) and passed
 * through {@link TfIdfVectorizer}, the same pipeline the scorer uses. Only the source video is known
 * when the query is built, so the IDF is the same for every term and the ranking comes from the field
 * weights and repetition: a word in both the title and the tags ranks above a word in the title only,
 * which ranks above a word in one tag. Ties keep their order of first appearance, title first.
 *
 * <p>Words come from {@link TextNormalizer}, so search and scoring agree on what a word is (Unicode
 * normalisation, links removed, joiners kept inside Hindi and Persian words). A few extra words that
 * say nothing about a video's topic are also skipped.
 */
public final class CandidateQueryBuilder {

    static final int MAX_QUERY_TERMS = 8;

    /** Common in titles but useless for finding similar videos; English filler words are already removed. */
    private static final Set<String> QUERY_STOP_WORDS = Set.of("official", "video", "new");

    private CandidateQueryBuilder() {
    }

    public static String build(VideoMetadata source) {
        Map<String, Double> terms = DocumentTerms.titleAndTagTerms(source);
        terms.keySet().removeAll(QUERY_STOP_WORDS);
        if (terms.isEmpty()) {
            return "";
        }
        Map<String, Double> vector = TfIdfVectorizer.fit(List.of(terms)).vectorize(terms);

        List<String> ranked = new ArrayList<>(vector.keySet());
        ranked.sort(Comparator.comparingDouble((String term) -> vector.get(term)).reversed());
        return String.join(" ", ranked.subList(0, Math.min(MAX_QUERY_TERMS, ranked.size())));
    }
}
