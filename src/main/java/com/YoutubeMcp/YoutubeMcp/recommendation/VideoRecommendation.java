package com.YoutubeMcp.YoutubeMcp.recommendation;

import java.util.List;

/** Ranked candidate with the account or topic signals that contributed to its score. */
public record VideoRecommendation(String videoId, String title, String channelTitle,
                                  String url, double score, List<String> profileSignals) {
    public VideoRecommendation {
        profileSignals = List.copyOf(profileSignals);
        if (!Double.isFinite(score) || score < 0 || score > 1) {
            throw new IllegalArgumentException("score must be between 0 and 1");
        }
    }
}
