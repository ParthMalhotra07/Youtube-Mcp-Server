package com.YoutubeMcp.YoutubeMcp.recommendation;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** MCP entry point for FR-09. Account identity comes from the OAuth security context. */
@Component
@Profile("youtube")
public class RecommendationMcpTools {
    private static final int MAX_EXCLUDED_VIDEO_IDS = 50;
    private static final int MAX_TOPIC_LENGTH = 500;

    private final YoutubeAccountReader reader;

    public RecommendationMcpTools(YoutubeAccountReader reader) {
        this.reader = reader;
    }

    @McpTool(name = "personalised_video_recommendations",
            description = "Find videos using OAuth-authorised likes, subscriptions and playlist metadata. Does not use watch history or viewing duration. Supply prior video IDs in excludeVideoIds to avoid repeating them; no recommendation history is stored.")
    public RecommendationResponse personalisedVideoRecommendations(
            @McpToolParam(description = "Optional topic to focus candidate discovery. When supplied, results must match its searchable terms and account signals personalize ranking within that topic. Without a topic, account metadata drives discovery. If no usable account signals exist, topic results are labelled non-personalised.", required = false)
            String topic,
            @McpToolParam(description = "Number of results to return (1 to 10).", required = false)
            Integer maxResults,
            @McpToolParam(description = "Optional YouTube video IDs from earlier results to exclude (up to 50).", required = false)
            List<String> excludeVideoIds) {
        if (topic != null && topic.length() > MAX_TOPIC_LENGTH) {
            throw new IllegalArgumentException("topic must contain at most 500 characters");
        }
        if (topic != null && !topic.isBlank() && InterestText.tokens(topic).isEmpty()) {
            throw new IllegalArgumentException("topic must contain searchable terms");
        }
        int results = maxResults == null ? 10 : maxResults;
        if (results < 1 || results > 10) {
            throw new IllegalArgumentException("maxResults must be between 1 and 10");
        }
        if (excludeVideoIds != null && excludeVideoIds.size() > MAX_EXCLUDED_VIDEO_IDS) {
            throw new IllegalArgumentException("excludeVideoIds must contain at most 50 IDs");
        }
        var excluded = new HashSet<String>();
        if (excludeVideoIds != null) {
            for (var videoId : excludeVideoIds) {
                if (videoId == null || !videoId.matches("[A-Za-z0-9_-]{11}")) {
                    throw new IllegalArgumentException("excludeVideoIds must contain valid YouTube video IDs");
                }
                excluded.add(videoId);
            }
        }
        return reader.recommend(new RecommendationRequest(results, 50, 2), topic, Set.copyOf(excluded));
    }
}
