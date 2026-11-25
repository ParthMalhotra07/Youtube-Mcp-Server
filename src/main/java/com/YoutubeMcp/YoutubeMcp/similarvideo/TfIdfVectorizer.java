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
 *
 * <p>With a single video (N = 1) every word has IDF 1, so the weights are plain counts: a corpus
 * of one cannot tell common words from rare ones. A word the corpus has never seen is treated as
 * having document frequency 0, which gives it the highest IDF.
 */
public final class TfIdfVectorizer {

    private final Map<String, Double> idf;
    private final double unseenIdf;

    private TfIdfVectorizer(Map<String, Double> idf, double unseenIdf) {
        this.idf = idf;
        this.unseenIdf = unseenIdf;
    }

    /** Learns the IDF of every word from the weighted term counts of all videos in the corpus. */
    public static TfIdfVectorizer fit(Collection<Map<String, Double>> corpus) {
        Map<String, Integer> documentFrequency = new HashMap<>();
        int documents = 0;
        if (corpus != null) {
            for (Map<String, Double> document : corpus) {
                documents++;
                if (document != null) {
                    for (String term : document.keySet()) {
                        documentFrequency.merge(term, 1, Integer::sum);
                    }
                }
            }
        }

        int n = documents;
        Map<String, Double> idf = new HashMap<>();
        documentFrequency.forEach((term, df) -> idf.put(term, smoothedIdf(n, df)));
        return new TfIdfVectorizer(idf, smoothedIdf(n, 0));
    }

    /**
     * The sparse TF-IDF vector of one video: only words that occur in it have an entry. Words with
     * a missing, zero, negative or non-finite weight are ignored.
     */
    public Map<String, Double> vectorize(Map<String, Double> termWeights) {
        Map<String, Double> vector = new LinkedHashMap<>();
        if (termWeights == null) {
            return vector;
        }
        termWeights.forEach((term, weight) -> {
            if (weight != null && Double.isFinite(weight) && weight > 0.0) {
                vector.put(term, weight * idf(term));
            }
        });
        return vector;
    }

    public double idf(String term) {
        return idf.getOrDefault(term, unseenIdf);
    }

    private static double smoothedIdf(int documents, int documentFrequency) {
        return Math.log((1.0 + documents) / (1.0 + documentFrequency)) + 1.0;
    }
}
