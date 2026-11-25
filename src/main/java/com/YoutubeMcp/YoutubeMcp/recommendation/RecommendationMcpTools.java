package com.YoutubeMcp.YoutubeMcp.recommendation;

import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** MCP entry point for FR-09. Account identity comes from the OAuth security context. */
@Component
@Profile("youtube")
public class RecommendationMcpTools {
    private final YoutubeAccountReader reader;

    public RecommendationMcpTools(YoutubeAccountReader reader) {
        this.reader = reader;
    }

    @McpTool(name = "personalised_video_recommendations",
            description = "Find videos using OAuth-authorised likes, subscriptions and playlist metadata. Does not use watch history or viewing duration.")
    public RecommendationResponse personalisedVideoRecommendations(
            @McpToolParam(description = "Optional search topic when account metadata has no searchable text. Available account category or channel signals may still affect ranking; with no usable account signals, results are labelled non-personalised.", required = false)
            String topic,
            @McpToolParam(description = "Number of results to return (1 to 10).", required = false)
            Integer maxResults) {
        int results = maxResults == null ? 10 : maxResults;
        if (results < 1 || results > 10) {
            throw new IllegalArgumentException("maxResults must be between 1 and 10");
        }
        return reader.recommend(new RecommendationRequest(results, 50, 2), topic);
    }
}
