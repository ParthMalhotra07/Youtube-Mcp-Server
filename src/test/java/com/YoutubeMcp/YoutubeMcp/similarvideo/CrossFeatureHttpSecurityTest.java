package com.YoutubeMcp.YoutubeMcp.similarvideo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.json.jackson3.JacksonMcpJsonMapper;
import io.modelcontextprotocol.spec.McpSchema;
import java.net.http.HttpRequest;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.util.ClassUtils;
import tools.jackson.databind.json.JsonMapper;

/**
 * Cross-feature security over the real MCP transport (Streamable HTTP with the team's bearer token,
 * profile {@code youtube}): similar-video discovery works with the API key alone, the account-based
 * tools of other features refuse a caller who has not connected Google, the endpoint refuses a missing
 * or wrong token, and no response contains a key, token or client secret.
 *
 * <p>Runs only when the team's shared security setup is on the classpath, that is after the feature
 * branches are merged; on this feature branch alone it is skipped. YouTube is the fixture server, so
 * no network and no credentials are used.
 */
@EnabledIf("teamSecuritySetupIsPresent")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "youtube.api-key=cross-feature-synthetic-api-key",
        "spring.security.oauth2.client.registration.google.client-id=synthetic-client",
        "spring.security.oauth2.client.registration.google.client-secret=cross-feature-synthetic-secret",
        "YOUTUBE_MCP_TOKEN=cross-feature-synthetic-bearer"
})
@ActiveProfiles("youtube")
@Import(FixtureYouTubeConfiguration.class)
class CrossFeatureHttpSecurityTest {

    private static final String API_KEY = "cross-feature-synthetic-api-key";
    private static final String MCP_TOKEN = "cross-feature-synthetic-bearer";
    private static final String CLIENT_SECRET = "cross-feature-synthetic-secret";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @TempDir
    static Path state;

    @LocalServerPort
    int port;

    private McpSyncClient mcp;
    private final List<String> responses = new ArrayList<>();

    static boolean teamSecuritySetupIsPresent() {
        return ClassUtils.isPresent("com.YoutubeMcp.YoutubeMcp.recommendation.YoutubeOAuthConfiguration",
                CrossFeatureHttpSecurityTest.class.getClassLoader());
    }

    @DynamicPropertySource
    static void localState(DynamicPropertyRegistry properties) {
        properties.add("youtube.quota.state-file", () -> state.resolve("quota.properties").toString());
        properties.add("youtube.playlist.state-file", () -> state.resolve("proposals.json").toString());
    }

    private McpSyncClient client(String bearer) {
        HttpRequest.Builder request = HttpRequest.newBuilder();
        if (bearer != null) {
            request.header("Authorization", "Bearer " + bearer);
        }
        var transport = HttpClientStreamableHttpTransport.builder("http://127.0.0.1:" + port)
                .endpoint("/mcp").openConnectionOnStartup(false)
                .jsonMapper(new JacksonMcpJsonMapper(JSON)).requestBuilder(request).build();
        return McpClient.sync(transport).requestTimeout(Duration.ofSeconds(10)).build();
    }

    @BeforeEach
    void connect() {
        mcp = client(MCP_TOKEN);
        mcp.initialize();
    }

    @AfterEach
    void closeAndCheckForSecrets() {
        if (mcp != null) {
            mcp.close();
        }
        for (String response : responses) {
            assertThat(response).doesNotContain(API_KEY, MCP_TOKEN, CLIENT_SECRET, "ya29.", "Bearer ");
        }
    }

    private McpSchema.CallToolResult call(String tool, Map<String, Object> arguments) {
        McpSchema.CallToolResult result = mcp.callTool(new McpSchema.CallToolRequest(tool, arguments));
        responses.add(String.valueOf(result.content()) + result.structuredContent());
        return result;
    }

    private static String text(McpSchema.CallToolResult result) {
        return ((McpSchema.TextContent) result.content().get(0)).text();
    }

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
        McpSchema.CallToolResult recommendations = call("personalised_video_recommendations", Map.of());
        McpSchema.CallToolResult engagement = call("analyze_youtube_engagement", Map.of(
                "earlierStart", "2026-11-01", "earlierEnd", "2026-11-01",
                "laterStart", "2026-11-02", "laterEnd", "2026-11-02"));
        McpSchema.CallToolResult proposal = call("propose_youtube_playlist", Map.of(
                "title", "Synthetic", "topic", "pasta", "targetDurationSeconds", 180,
                "maxVideoDurationSeconds", 120, "preferredLanguage", "en"));

        // The arguments are valid, so a refusal must be about the missing Google connection, not the input.
        for (McpSchema.CallToolResult refused : List.of(recommendations, engagement, proposal)) {
            assertThat(refused.isError()).isTrue();
            assertThat(text(refused)).doesNotContainIgnoringCase("validation failed");
        }
        assertThat(text(recommendations)).contains("Connect");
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
