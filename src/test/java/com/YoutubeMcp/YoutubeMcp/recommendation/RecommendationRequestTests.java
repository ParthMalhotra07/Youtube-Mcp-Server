package com.YoutubeMcp.YoutubeMcp.recommendation;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RecommendationRequestTests {
    @Test
    void defaultsRespectWorkflowLimits() {
        var request = RecommendationRequest.defaults();
        assertEquals(10, request.maxResults());
        assertEquals(50, request.candidateLimit());
        assertEquals(2, request.maxPagesPerEndpoint());
    }

    @Test
    void rejectsRequestsOutsideQuotaBounds() {
        assertThrows(IllegalArgumentException.class, () -> new RecommendationRequest(1, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> new RecommendationRequest(10, 51, 1));
        assertThrows(IllegalArgumentException.class, () -> new RecommendationRequest(0, 50, 1));
        assertThrows(IllegalArgumentException.class, () -> new RecommendationRequest(11, 10, 1));
        assertThrows(IllegalArgumentException.class, () -> new RecommendationRequest(10, 50, 0));
        assertThrows(IllegalArgumentException.class, () -> new RecommendationRequest(10, 50, 3));
    }

    @Test
    void acceptsSmallWorkflow() {
        assertDoesNotThrow(() -> new RecommendationRequest(1, 1, 1));
    }
}
