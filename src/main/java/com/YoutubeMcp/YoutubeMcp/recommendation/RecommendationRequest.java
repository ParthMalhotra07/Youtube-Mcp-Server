package com.YoutubeMcp.YoutubeMcp.recommendation;

/** Bounded inputs for a recommendation workflow (NFR-03). */
public record RecommendationRequest(int maxResults, int candidateLimit, int maxPagesPerEndpoint) {
    public RecommendationRequest {
        if (candidateLimit < 1 || candidateLimit > 50) {
            throw new IllegalArgumentException("candidateLimit must be between 1 and 50");
        }
        if (maxResults < 1 || maxResults > candidateLimit) {
            throw new IllegalArgumentException("maxResults must be between 1 and candidateLimit");
        }
        if (maxPagesPerEndpoint < 1 || maxPagesPerEndpoint > 2) {
            throw new IllegalArgumentException("maxPagesPerEndpoint must be 1 or 2");
        }
    }

    public static RecommendationRequest defaults() {
        return new RecommendationRequest(10, 50, 2);
    }
}
