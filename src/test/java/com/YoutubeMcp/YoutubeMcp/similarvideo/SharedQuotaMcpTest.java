package com.YoutubeMcp.YoutubeMcp.similarvideo;

import static org.assertj.core.api.Assertions.assertThat;

import io.modelcontextprotocol.spec.McpSchema;
import java.nio.file.Files;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.annotation.DirtiesContext;
import tools.jackson.databind.JsonNode;

/**
 * End-to-end MCP verification that all features share one {@link QuotaTracker} /
 * {@code DailyQuotaBudget} ledger: spending quota in one feature reduces the remaining balance
 * reported by {@code youtube://quota} and causes an over-budget workflow in another feature to be
 * rejected before its first provider call.
 */
@EnabledIf("teamSecuritySetupIsPresent")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class SharedQuotaMcpTest extends SharedMcpEndpointSupport {

    @Autowired
    QuotaTracker quota;

    @Autowired
    FixtureYouTubeServer youtube;

    @Test
    void spendingQuotaInOneFeatureReducesSharedBalanceForAnother() throws Exception {
        try {
            Files.deleteIfExists(state.resolve("quota.properties"));
            quota.charge(quota.remaining() - 350);

            McpSchema.CallToolResult first = call("find_similar_videos", Map.of("videoUrlOrId", "abcdEFGhi12"));
            assertThat(first.isError()).isFalse();

            McpSchema.ReadResourceResult quotaAfter =
                    mcp.readResource(new McpSchema.ReadResourceRequest("youtube://quota"));
            JsonNode quotaJson = JSON.readTree(((McpSchema.TextResourceContents) quotaAfter.contents().get(0)).text());
            assertThat(quotaJson.get("remainingEstimate").asInt()).isEqualTo(248);

            int beforeOverBudget = youtube.requestCount();
            McpSchema.CallToolResult second = call("find_similar_channels",
                    Map.of("channelUrlHandleOrId", "UCseedChannel00000000001"));
            assertThat(second.isError()).isTrue();
            assertThat(JSON.readTree(text(second)).get("error").get("code").asString())
                    .isEqualTo("QUOTA_BUDGET_EXCEEDED");
            assertThat(youtube.requestCount()).isEqualTo(beforeOverBudget);
        } finally {
            Files.deleteIfExists(state.resolve("quota.properties"));
        }
    }
}
