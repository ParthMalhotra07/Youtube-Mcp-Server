package com.YoutubeMcp.YoutubeMcp.resources;

import com.YoutubeMcp.YoutubeMcp.engagement.EngagementMcpTools;
import com.YoutubeMcp.YoutubeMcp.playlist.PlaylistMcpTools;
import com.YoutubeMcp.YoutubeMcp.recommendation.RecommendationMcpTools;
import com.YoutubeMcp.YoutubeMcp.similarchannel.SimilarChannelsTool;
import com.YoutubeMcp.YoutubeMcp.similarvideo.QuotaTracker;
import com.YoutubeMcp.YoutubeMcp.similarvideo.SimilarVideosTool;
import org.springframework.ai.mcp.annotation.McpResource;
import org.springframework.context.ApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Read-only MCP resources exposing server capabilities and quota status (SRS FR-01, FR-02).
 *
 * <p>Both resources make zero YouTube API calls and expose no credentials or private account data.
 * They inspect only the running Spring configuration and the local quota ledger.
 */
@Component
public class ServerInfoResources {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final QuotaTracker quotaTracker;
    private final Environment environment;
    private final ApplicationContext context;

    public ServerInfoResources(QuotaTracker quotaTracker, Environment environment, ApplicationContext context) {
        this.quotaTracker = quotaTracker;
        this.environment = environment;
        this.context = context;
    }

    /**
     * FR-01 / FR-02 — Capabilities resource.
     * Describes the tools and resources available in the running configuration and which
     * operations require OAuth authorization or explicit user approval.
     */
    @McpResource(
            uri = "youtube://capabilities",
            name = "Server capabilities",
            description = "Lists the MCP tools and resources available in this running configuration, "
                    + "including which operations require OAuth authorization or explicit user approval. "
                    + "Read-only; makes zero YouTube API calls.",
            mimeType = "application/json")
    public String capabilities() {
        ObjectNode root = JSON.createObjectNode();
        root.put("server", "YouTube Video Intelligence MCP Server");
        root.put("version", "1.0.0");
        root.put("makesYouTubeApiCalls", false);

        ArrayNode profiles = root.putArray("activeProfiles");
        for (String profile : environment.getActiveProfiles()) {
            profiles.add(profile);
        }

        boolean hasRecommendations = hasBean(RecommendationMcpTools.class);
        boolean hasEngagement = hasBean(EngagementMcpTools.class);
        boolean hasPlaylists = hasBean(PlaylistMcpTools.class);
        root.put("oauthFeaturesEnabled", hasRecommendations || hasEngagement || hasPlaylists);

        ArrayNode tools = root.putArray("tools");
        if (hasBean(SimilarVideosTool.class)) {
            addTool(tools, "find_similar_videos",
                    "Find YouTube videos similar to a given video (FR-1) from public metadata.",
                    true, false, "none (server API key)", false, null, "102 units");
        }
        if (hasBean(SimilarChannelsTool.class)) {
            addTool(tools, "find_similar_channels",
                    "Find YouTube channels similar to a given channel (FR-2) from public metadata.",
                    true, false, "none (server API key)", false, null, "102 units");
        }
        if (hasRecommendations) {
            addTool(tools, "personalised_video_recommendations",
                    "Recommend videos using OAuth-authorised likes, subscriptions, and playlists (FR-3).",
                    true, true, "Google OAuth 2.0 (youtube.readonly)", false, null, "up to 210 units");
        }
        if (hasEngagement) {
            addTool(tools, "analyze_youtube_engagement",
                    "Summarize OAuth-authorised likes, playlists, and subscriptions across two UTC periods (FR-4).",
                    true, true, "Google OAuth 2.0 (youtube.readonly)", false, null, "up to 10 units");
        }
        if (hasPlaylists) {
            addTool(tools, "propose_youtube_playlist",
                    "Build a constraint-filtered private playlist preview without writing to YouTube (FR-5).",
                    true, true, "Google OAuth 2.0 (youtube.readonly)", false, null, "2 to 202 units");
            addTool(tools, "create_confirmed_youtube_playlist",
                    "Create a private YouTube playlist from an explicitly approved preview snapshot (FR-5).",
                    false, true, "Google OAuth 2.0 (youtube.force-ssl)", true,
                    "snapshot-bound browser confirmation", "51 + 50 per inserted video");
        }

        ArrayNode resources = root.putArray("resources");
        addResource(resources, "uri", "youtube://capabilities",
                "Describes tools and resources available in the running configuration.",
                false, false);
        addResource(resources, "uri", "youtube://quota",
                "Local estimate of daily YouTube API quota budget, usage, active reservations, and remaining balance.",
                false, false);
        if (hasPlaylists) {
            addResource(resources, "uriTemplate", "youtube://playlist-proposals/{proposalId}",
                    "Owner-only read of the current playlist proposal for the authenticated account.",
                    true, true);
        }

        return JSON.writeValueAsString(root);
    }

    /**
     * FR-01 / FR-02 — Quota status resource.
     * Returns the configured daily budget, locally estimated usage and active reservations, and
     * remaining balance. All numbers are clearly labelled as local estimates.
     */
    @McpResource(
            uri = "youtube://quota",
            name = "Quota status",
            description = "Returns the configured daily YouTube API quota budget, locally estimated "
                    + "usage, active reservations, and remaining balance. Numbers are local estimates "
                    + "only; makes zero YouTube API calls.",
            mimeType = "application/json")
    public String quotaStatus() {
        int budget = quotaTracker.dailyBudget();
        int used = quotaTracker.usedToday();
        int reservations = quotaTracker.activeReservations();
        int remaining = quotaTracker.remaining();

        ObjectNode root = JSON.createObjectNode();
        root.put("isLocalEstimate", true);
        root.put("makesYouTubeApiCalls", false);
        root.put("estimateNotice",
                "Local estimates only. Tracked locally by this server; actual Google Cloud project quota usage may differ.");
        root.put("resetZone", "America/Los_Angeles");
        root.put("unit", "YouTube Data API v3 units");
        root.put("dailyBudget", budget);
        root.put("estimatedUsedToday", used);
        root.put("activeReservations", reservations);
        root.put("remainingEstimate", remaining);
        return JSON.writeValueAsString(root);
    }

    private boolean hasBean(Class<?> type) {
        return context.getBeanNamesForType(type, false, false).length > 0;
    }

    private static void addTool(ArrayNode tools, String name, String description, boolean readOnly,
                                boolean requiresAuthorization, String authorizationType,
                                boolean requiresUserApproval, String approvalMechanism,
                                String estimatedQuotaUnits) {
        ObjectNode node = tools.addObject();
        node.put("name", name);
        node.put("description", description);
        node.put("readOnly", readOnly);
        node.put("requiresAuthorization", requiresAuthorization);
        node.put("authorizationType", authorizationType);
        node.put("requiresUserApproval", requiresUserApproval);
        if (approvalMechanism != null) {
            node.put("approvalMechanism", approvalMechanism);
        }
        node.put("estimatedQuotaUnits", estimatedQuotaUnits);
    }

    private static void addResource(ArrayNode resources, String uriField, String uriValue,
                                    String description, boolean requiresAuthorization, boolean ownerRestricted) {
        ObjectNode node = resources.addObject();
        node.put(uriField, uriValue);
        node.put("description", description);
        node.put("readOnly", true);
        node.put("requiresAuthorization", requiresAuthorization);
        node.put("requiresUserApproval", false);
        node.put("ownerRestricted", ownerRestricted);
        node.put("makesYouTubeApiCalls", false);
    }
}
