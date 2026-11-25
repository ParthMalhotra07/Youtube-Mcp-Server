package com.YoutubeMcp.YoutubeMcp.recommendation;

import java.util.List;

public record RecommendationResponse(List<VideoRecommendation> recommendations,
                                     boolean personalised,
                                     List<String> disclosures,
                                     int candidatesConsidered,
                                     String notice) {
    public RecommendationResponse {
        recommendations = List.copyOf(recommendations);
        disclosures = List.copyOf(disclosures);
    }
}
