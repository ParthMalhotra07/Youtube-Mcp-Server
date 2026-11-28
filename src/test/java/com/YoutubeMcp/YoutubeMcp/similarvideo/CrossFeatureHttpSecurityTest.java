package com.YoutubeMcp.YoutubeMcp.similarvideo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.spec.McpSchema;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;

/**
 * Cross-feature security over the real MCP transport: similar-video discovery works with the API key
 * alone, the account-based tools of other features refuse a caller who has not connected Google, the
 * endpoint refuses a missing or wrong token, and no response contains a key, token or client secret.
 * Runs only after the feature branches are merged (see {@link SharedMcpEndpointSupport}).
 */
@EnabledIf("teamSecuritySetupIsPresent")
class CrossFeatureHttpSecurityTest extends SharedMcpEndpointSupport {

    @Test
    void everyFeaturesToolIsListedOnTheSharedEndpoint() {
        List<String> tools = mcp.listTools().tools().stream().map(McpSchema.Tool::name).toList();

        assertThat(tools).contains("find_similar_videos", "personalised_video_recommendations");
    }

    @Test
    void similarVideosWorkWithTheApiKeyAloneWithoutAnyGoogleSignIn() {
        McpSchema.CallToolResult result = call("find_similar_videos", Map.of("videoUrlOrId", "abcdEFGhi12"));

        assertThat(result.isError()).isFalse();
        assertThat(JSON.readTree(text(result)).get("items")).isNotEmpty();
    }

    @Test
    void accountBasedToolsRefuseACallerWhoHasNotConnectedGoogle() {
        // Valid arguments for each account-based tool. Only the tools this build actually serves are called:
        // which features are present depends on which branches have been merged.
        Map<String, Map<String, Object>> accountTools = Map.of(
                "personalised_video_recommendations", Map.of(),
                "analyze_youtube_engagement", Map.of("earlierStart", "2026-11-01", "earlierEnd", "2026-11-01",
                        "laterStart", "2026-11-02", "laterEnd", "2026-11-02"),
                "propose_youtube_playlist", Map.of("title", "Synthetic", "topic", "pasta",
                        "targetDurationSeconds", 180, "maxVideoDurationSeconds", 120, "preferredLanguage", "en"));
        List<String> served = mcp.listTools().tools().stream().map(McpSchema.Tool::name)
                .filter(accountTools::containsKey).toList();
        assertThat(served).as("at least one account-based tool").isNotEmpty();

        for (String tool : served) {
            McpSchema.CallToolResult refused = call(tool, accountTools.get(tool));
            // The arguments are valid, so a refusal must be about the missing Google connection, not the input.
            assertThat(refused.isError()).as(tool).isTrue();
            assertThat(text(refused)).as(tool).doesNotContainIgnoringCase("validation failed").contains("Connect");
        }
    }

    @Test
    void theEndpointRefusesAMissingOrWrongToken() {
        assertThatThrownBy(() -> {
            try (McpSyncClient anonymous = client(null)) {
                anonymous.initialize();
            }
        }).isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> {
            try (McpSyncClient wrong = client("not-the-token")) {
                wrong.initialize();
            }
        }).isInstanceOf(RuntimeException.class);
    }
}
