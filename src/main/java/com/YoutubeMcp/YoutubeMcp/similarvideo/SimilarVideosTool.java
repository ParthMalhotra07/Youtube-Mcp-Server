package com.YoutubeMcp.YoutubeMcp.similarvideo;

import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

/** MCP entry point for feature 4.1 (FR-01 to FR-05). Read-only: it never changes anything on YouTube. */
@Component
public class SimilarVideosTool {

    private final SimilarVideoService service;

    public SimilarVideosTool(SimilarVideoService service) {
        this.service = service;
    }

    @McpTool(name = "find_similar_videos",
            description = "Find YouTube videos similar to a given video, based on public metadata only (title, tags, "
                    + "description, category, channel and length). Accepts a YouTube URL (watch, youtu.be, shorts, "
                    + "embed, live) or an 11-character video ID. Returns a ranked list with title, channel, URL, "
                    + "duration and a similarity score from 0 to 1. These are not YouTube's own related videos. "
                    + "Read-only; uses about 102 units of the daily YouTube API quota per call.")
    public SimilarVideoResult findSimilarVideos(
            @McpToolParam(description = "YouTube video URL or 11-character video ID.", required = true)
            String videoUrlOrId,
            @McpToolParam(description = "Number of similar videos to return (1 to 50, default 10).", required = false)
            Integer maxResults) {
        return service.findSimilar(videoUrlOrId, maxResults == null ? Ranker.DEFAULT_RESULTS : maxResults);
    }
}
