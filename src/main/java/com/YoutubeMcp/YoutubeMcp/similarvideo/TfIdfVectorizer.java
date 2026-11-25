package com.YoutubeMcp.YoutubeMcp.similarvideo;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * TF-IDF weighting, fitted on the source video plus its candidates.
 *
 * <p>A word's weight in a video is its (boosted) count in that video times the word's inverse
 * document frequency, so words found in every video count little and rare words count more.
 * IDF is smoothed: {@code idf(t) = ln((1 + N) / (1 + df(t))) + 1}, which is never zero and
 * never divides by zero.
 */
public final class TfIdfVectorizer {

    private final Map<String, Double> idf;

    private TfIdfVectorizer(Map<String, Double> idf) {
        this.idf = idf;
    }

    /** Learns the IDF of every word from the weighted term counts of all videos in the corpus. */
    public static TfIdfVectorizer fit(Collection<Map<String, Double>> corpus) {
        Map<String, Integer> documentFrequency = new HashMap<>();
        for (Map<String, Double> document : corpus) {
            for (String term : document.keySet()) {
                documentFrequency.merge(term, 1, Integer::sum);
            }
        }

        int documents = corpus.size();
        Map<String, Double> idf = new HashMap<>();
        documentFrequency.forEach((term, df) -> idf.put(term, Math.log((1.0 + documents) / (1.0 + df)) + 1.0));
        return new TfIdfVectorizer(idf);
    }

    /** The sparse TF-IDF vector of one video: only words that occur in it have an entry. */
    public Map<String, Double> vectorize(Map<String, Double> termWeights) {
        Map<String, Double> vector = new LinkedHashMap<>();
        termWeights.forEach((term, weight) -> vector.put(term, weight * idf.get(term)));
        return vector;
    }

    public double idf(String term) {
        return idf.get(term);
    }
}
