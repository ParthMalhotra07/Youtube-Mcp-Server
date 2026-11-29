package com.YoutubeMcp.YoutubeMcp.similarvideo;

import static org.assertj.core.api.Assertions.assertThat;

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
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.util.ClassUtils;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Base for tests that use the whole application through the team's shared MCP endpoint: Streamable
 * HTTP at {@code /mcp} with the team's bearer token, profile {@code youtube}, synthetic Google client
 * settings, and YouTube replaced by {@link FixtureYouTubeServer}. No network, no real credentials.
 *
 * <p>Subclasses add {@code @EnabledIf("teamSecuritySetupIsPresent")}: the shared endpoint security
 * comes from the team's branches, so on this feature branch alone such tests are skipped. After every
 * test, no response may contain the API key, the MCP token, the client secret or an OAuth token.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "youtube.api-key=" + SharedMcpEndpointSupport.API_KEY,
        "spring.security.oauth2.client.registration.google.client-id=synthetic-client",
        "spring.security.oauth2.client.registration.google.client-secret=" + SharedMcpEndpointSupport.CLIENT_SECRET,
        "YOUTUBE_MCP_TOKEN=" + SharedMcpEndpointSupport.MCP_TOKEN
})
@ActiveProfiles("youtube")
@Import(FixtureYouTubeConfiguration.class)
abstract class SharedMcpEndpointSupport {

    static final String API_KEY = "cross-feature-synthetic-api-key";
    static final String MCP_TOKEN = "cross-feature-synthetic-bearer";
    static final String CLIENT_SECRET = "cross-feature-synthetic-secret";
    static final JsonMapper JSON = JsonMapper.builder().build();

    @TempDir
    static Path state;

    @LocalServerPort
    int port;

    McpSyncClient mcp;
    final List<String> responses = new ArrayList<>();

    static boolean teamSecuritySetupIsPresent() {
        return ClassUtils.isPresent("com.YoutubeMcp.YoutubeMcp.recommendation.YoutubeOAuthConfiguration",
                SharedMcpEndpointSupport.class.getClassLoader());
    }

    @DynamicPropertySource
    static void localState(DynamicPropertyRegistry properties) {
        properties.add("youtube.quota.state-file", () -> state.resolve("quota.properties").toString());
        properties.add("youtube.playlist.state-file", () -> state.resolve("proposals.json").toString());
    }

    McpSyncClient client(String bearer) {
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

    /** Calls a tool; a failure must come back as a result, never as a transport error. */
    McpSchema.CallToolResult call(String tool, Map<String, Object> arguments) {
        McpSchema.CallToolResult result = mcp.callTool(McpSchema.CallToolRequest.builder(tool).arguments(arguments).build());
        responses.add(String.valueOf(result.content()) + result.structuredContent());
        return result;
    }

    static String text(McpSchema.CallToolResult result) {
        return ((McpSchema.TextContent) result.content().get(0)).text();
    }

    /** The error code of a {@code find_similar_videos} error result. */
    static String similarVideosErrorCode(McpSchema.CallToolResult result) {
        assertThat(result.isError()).as("expected an error result").isTrue();
        JsonNode body = JSON.readTree(text(result));
        return body.get("error").get("code").asString();
    }
}
