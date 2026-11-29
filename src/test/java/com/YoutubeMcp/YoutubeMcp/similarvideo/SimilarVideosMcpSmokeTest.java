package com.YoutubeMcp.YoutubeMcp.similarvideo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;

import io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification;
import io.modelcontextprotocol.spec.McpSchema;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * MCP smoke test (TQ-3): the whole application starts, the MCP server lists {@code find_similar_videos},
 * and calling it through the server's own tool handler works end to end with a mock YouTube provider
 * (TQ-5: no network, no quota).
 *
 * <p>It calls the registered handler, not the HTTP transport. The transport (Streamable HTTP with a
 * bearer token) is shared by all tools and is tested over HTTP in {@link CrossFeatureHttpSecurityTest},
 * {@link CrossFeatureNegativeTest} and the all-features system test.
 */
@SpringBootTest(properties = "youtube.api-key=SYNTHETIC-TEST-KEY")
class SimilarVideosMcpSmokeTest {

    private static final String SOURCE_ID = "abcdEFGhi12";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @MockitoBean
    YouTubeProvider provider;

    @Autowired
    @Qualifier("toolSpecs")
    List<SyncToolSpecification> toolSpecs;

    private static VideoMetadata video(String id, String title) {
        return new VideoMetadata(id, title, "a secret description", List.of("pasta", "carbonara"), "26", "UCchannel",
                "Kitchen", Instant.EPOCH, Duration.ofMinutes(5), "en");
    }

    @BeforeEach
    void stubProvider() {
        when(provider.getVideo(SOURCE_ID)).thenReturn(video(SOURCE_ID, "Easy Pasta Carbonara"));
        when(provider.searchVideoIds(anyString(), anyInt())).thenReturn(List.of("aaaaaaaaaaa", "bbbbbbbbbbb"));
        when(provider.getVideos(anyList())).thenReturn(List.of(
                video("aaaaaaaaaaa", "Creamy Pasta Carbonara"), video("bbbbbbbbbbb", "Carbonara Pasta Classic")));
    }

    private SyncToolSpecification tool() {
        return toolSpecs.stream().filter(spec -> spec.tool().name().equals("find_similar_videos")).findFirst()
                .orElseThrow(() -> new AssertionError("find_similar_videos is not registered"));
    }

    private McpSchema.CallToolResult call(Map<String, Object> arguments) {
        return tool().callHandler().apply(null, McpSchema.CallToolRequest.builder("find_similar_videos").arguments(arguments).build());
    }

    private static String text(McpSchema.CallToolResult result) {
        return ((McpSchema.TextContent) result.content().get(0)).text();
    }

    @Test
    void theToolIsListedExactlyOnce() {
        assertThat(toolSpecs).filteredOn(spec -> spec.tool().name().equals("find_similar_videos")).hasSize(1);
    }

    @Test
    void theInputSchemaRequiresTheVideoAndMakesMaxResultsOptional() {
        Map<String, Object> schema = tool().tool().inputSchema();
        @SuppressWarnings("unchecked")
        Map<String, Object> properties = (Map<String, Object>) schema.get("properties");

        assertThat(schema.get("required")).isEqualTo(List.of("videoUrlOrId"));
        assertThat(properties).containsOnlyKeys("videoUrlOrId", "maxResults");
        assertThat(properties.get("videoUrlOrId").toString()).contains("type=string");
        assertThat(properties.get("maxResults").toString()).contains("type=integer");
    }

    @Test
    void clientsSeeAReadOnlyHarmlessTool() {
        McpSchema.Tool tool = tool().tool();

        assertThat(tool.title()).isEqualTo("Find similar YouTube videos");
        assertThat(tool.annotations().readOnlyHint()).isTrue();
        assertThat(tool.annotations().destructiveHint()).isFalse();
        assertThat(tool.annotations().idempotentHint()).isTrue();
        assertThat(tool.annotations().openWorldHint()).isTrue();
        assertThat(tool.description()).contains("not YouTube's related videos").contains("untrusted")
                .contains("102 units");
    }

    @Test
    void aValidCallReturnsRankedSimilarVideos() {
        McpSchema.CallToolResult result = call(Map.of("videoUrlOrId", "https://www.youtube.com/watch?v=" + SOURCE_ID,
                "maxResults", 5));

        assertThat(result.isError()).isFalse();
        JsonNode body = JSON.readTree(text(result));
        assertThat(body.get("source").get("videoId").asString()).isEqualTo(SOURCE_ID);
        assertThat(body.get("items")).hasSize(2);
        assertThat(body.get("items").get(0).get("rank").asInt()).isEqualTo(1);
    }

    @Test
    void anInvalidIdIsAnErrorResult() {
        McpSchema.CallToolResult result = call(Map.of("videoUrlOrId", "not a video"));

        assertThat(result.isError()).isTrue();
        assertThat(JSON.readTree(text(result)).get("error").get("code").asString()).isEqualTo("INVALID_VIDEO_ID");
    }

    @Test
    void aMissingVideoArgumentIsAnErrorResult() {
        McpSchema.CallToolResult result = call(new HashMap<>());

        assertThat(result.isError()).isTrue();
        assertThat(JSON.readTree(text(result)).get("error").get("code").asString()).isEqualTo("EMPTY_INPUT");
    }

    @Test
    void anOutOfRangeMaxResultsIsAnErrorResult() {
        McpSchema.CallToolResult result = call(Map.of("videoUrlOrId", SOURCE_ID, "maxResults", 51));

        assertThat(result.isError()).isTrue();
        assertThat(JSON.readTree(text(result)).get("error").get("code").asString()).isEqualTo("INVALID_MAX_RESULTS");
    }

    @Test
    void anUnavailableVideoIsAnErrorResult() {
        doThrow(new VideoUnavailableException()).when(provider).getVideo(SOURCE_ID);

        McpSchema.CallToolResult result = call(Map.of("videoUrlOrId", SOURCE_ID));

        assertThat(result.isError()).isTrue();
        assertThat(JSON.readTree(text(result)).get("error").get("code").asString()).isEqualTo("VIDEO_UNAVAILABLE");
    }

    @Test
    void theOutputNeverContainsTheKeyOrUnlistedMetadata() {
        String output = text(call(Map.of("videoUrlOrId", SOURCE_ID)));

        assertThat(output).doesNotContain("SYNTHETIC-TEST-KEY", "a secret description", "UCchannel", "carbonara\"]");
    }
}
