package com.YoutubeMcp.YoutubeMcp.similarvideo;

import static org.assertj.core.api.Assertions.assertThat;

import io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification;
import io.modelcontextprotocol.spec.McpSchema;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.annotation.DirtiesContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The shared integration harness itself works: the whole application answers from the fixture server. */
@SpringBootTest(properties = "youtube.api-key=harness-test-key")
@Import(FixtureYouTubeConfiguration.class)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class FixtureYouTubeConfigurationTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    @Qualifier("toolSpecs")
    List<SyncToolSpecification> toolSpecs;

    @Autowired
    FixtureYouTubeServer server;

    @Autowired
    YouTubeProvider provider;

    @Autowired
    QuotaTracker quota;

    private McpSchema.CallToolResult call(String input) {
        SyncToolSpecification tool = toolSpecs.stream()
                .filter(spec -> spec.tool().name().equals("find_similar_videos")).findFirst().orElseThrow();
        return tool.callHandler().apply(null,
                McpSchema.CallToolRequest.builder("find_similar_videos").arguments(Map.of("videoUrlOrId", input)).build());
    }

    private static JsonNode body(McpSchema.CallToolResult result) {
        return JSON.readTree(((McpSchema.TextContent) result.content().get(0)).text());
    }

    @Test
    void theApplicationAnswersFromTheFixtureServerThroughTheRealLayers() {
        assertThat(provider).isInstanceOf(CachingYouTubeProvider.class);
        int before = server.requestCount();
        int budgetBefore = quota.remaining();

        McpSchema.CallToolResult result = call("https://youtu.be/abcdEFGhi12");

        assertThat(result.isError()).isFalse();
        JsonNode body = body(result);
        assertThat(body.get("source").get("title").asString()).isEqualTo("Sample Cooking Video");
        assertThat(body.get("items")).isNotEmpty();
        assertThat(server.requestCount() - before).isEqualTo(3); // source, search, one batch
        assertThat(budgetBefore - quota.remaining()).isEqualTo(102);
    }

    @Test
    void aRepeatedRequestIsServedFromTheCache() {
        call("abcdEFGhi12");
        int after = server.requestCount();

        assertThat(call("abcdEFGhi12").isError()).isFalse();
        assertThat(server.requestCount()).isEqualTo(after);
    }

    @Test
    void anIdOutsideTheCatalogueBehavesLikeADeletedVideo() {
        McpSchema.CallToolResult result = call("zzzzzzzzzzz");

        assertThat(result.isError()).isTrue();
        assertThat(body(result).get("error").get("code").asString()).isEqualTo("VIDEO_UNAVAILABLE");
    }
}
