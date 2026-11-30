package com.YoutubeMcp.YoutubeMcp.recommendation;

import java.util.List;
import java.util.Map;

/** Ranked candidate with the account or topic signals that contributed to its score. */
public record VideoRecommendation(String videoId, String title, String channelTitle,
                                  String url, double score, List<String> profileSignals,
                                  Map<String, List<String>> profileSignalSources) {
    public VideoRecommendation {
        profileSignals = List.copyOf(profileSignals);
        profileSignalSources = profileSignalSources.entrySet().stream()
                .collect(java.util.stream.Collectors.toUnmodifiableMap(
                        Map.Entry::getKey, entry -> List.copyOf(entry.getValue())));
        if (!Double.isFinite(score) || score < 0 || score > 1) {
            throw new IllegalArgumentException("score must be between 0 and 1");
        }
    }

    public VideoRecommendation(String videoId, String title, String channelTitle,
                               String url, double score, List<String> profileSignals) {
        this(videoId, title, channelTitle, url, score, profileSignals, Map.of());
    }
}
