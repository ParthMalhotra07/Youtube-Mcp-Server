package com.YoutubeMcp.YoutubeMcp.similarvideo;

import java.util.Map;

/**
 * Cosine similarity between two sparse vectors: 1 means the same direction (same words in the
 * same proportions), 0 means no word in common.
 */
public final class CosineSimilarity {

    private CosineSimilarity() {
    }

    public static double between(Map<String, Double> a, Map<String, Double> b) {
        Map<String, Double> smaller = a.size() <= b.size() ? a : b;
        Map<String, Double> larger = smaller == a ? b : a;

        double dot = 0.0;
        for (Map.Entry<String, Double> entry : smaller.entrySet()) {
            Double other = larger.get(entry.getKey());
            if (other != null) { // only words both videos contain add to the dot product
                dot += entry.getValue() * other;
            }
        }
        return dot / (norm(a) * norm(b));
    }

    private static double norm(Map<String, Double> vector) {
        double sum = 0.0;
        for (double value : vector.values()) {
            sum += value * value;
        }
        return Math.sqrt(sum);
    }
}
