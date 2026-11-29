package com.YoutubeMcp.YoutubeMcp.similarvideo;

import java.util.Map;

/**
 * Cosine similarity between two sparse vectors: 1 means the same direction (same words in the
 * same proportions), 0 means no word in common.
 *
 * <p>A video with no usable words has no direction, so its similarity to anything is 0.0: "unknown"
 * is never reported as a match, and the result is never NaN.
 */
public final class CosineSimilarity {

    private CosineSimilarity() {
    }

    public static double between(Map<String, Double> a, Map<String, Double> b) {
        if (a == null || b == null || a.isEmpty() || b.isEmpty()) {
            return 0.0;
        }
        Map<String, Double> smaller = a.size() <= b.size() ? a : b;
        Map<String, Double> larger = smaller == a ? b : a;

        double dot = 0.0;
        for (Map.Entry<String, Double> entry : smaller.entrySet()) {
            Double other = larger.get(entry.getKey());
            if (other != null) { // only words both videos contain add to the dot product
                dot += entry.getValue() * other;
            }
        }

        double denominator = norm(a) * norm(b);
        if (denominator == 0.0 || !Double.isFinite(denominator) || !Double.isFinite(dot)) {
            return 0.0;
        }
        // Rounding can push a perfect match a hair above 1, so keep the result in [0, 1].
        return Math.max(0.0, Math.min(1.0, dot / denominator));
    }

    private static double norm(Map<String, Double> vector) {
        double sum = 0.0;
        for (double value : vector.values()) {
            sum += value * value;
        }
        return Math.sqrt(sum);
    }
}
