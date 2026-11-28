package com.YoutubeMcp.YoutubeMcp.recommendation;

import java.net.http.HttpRequest;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.json.jackson3.JacksonMcpJsonMapper;
import io.modelcontextprotocol.spec.McpSchema;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.security.oauth2.client.registration.google.client-id=synthetic-client",
        "spring.security.oauth2.client.registration.google.client-secret=synthetic-secret",
        "YOUTUBE_MCP_TOKEN=synthetic-mcp-bearer"
})
@ActiveProfiles("youtube")
class RecommendationMcpE2ETests {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String OWNER = "recommendation-test-account";
    private static final String SESSION_TOKEN = "synthetic-youtube-token";
    private static final String CANDIDATE_VIDEO = "BBBBBBBBBBB";

    @TempDir static Path state;
    @LocalServerPort int port;
    @Autowired ClientRegistrationRepository registrations;
    @Autowired OAuth2AuthorizedClientService clients;
    @Autowired ConnectedYoutubeAccount account;
    @MockitoBean YoutubeApi api;

    private McpSyncClient mcp;

    @DynamicPropertySource
    static void quotaState(DynamicPropertyRegistry properties) {
        properties.add("youtube.quota.state-file", () -> state.resolve("quota.properties").toString());
        properties.add("youtube.quota.daily-budget", () -> 10000);
    }

    @BeforeEach
    void connectAndInitializeMcpClient() {
        var registration = registrations.findByRegistrationId("google");
        var now = Instant.now();
        var token = new OAuth2AccessToken(OAuth2AccessToken.TokenType.BEARER, SESSION_TOKEN,
                now, now.plusSeconds(3600), Set.of(GoogleYoutubeTokenSource.READ_SCOPE));
        clients.saveAuthorizedClient(new OAuth2AuthorizedClient(registration, OWNER, token),
                UsernamePasswordAuthenticationToken.authenticated(OWNER, null, Set.of()));
        account.connect(OWNER);

        var transport = HttpClientStreamableHttpTransport.builder("http://127.0.0.1:" + port)
                .endpoint("/mcp").openConnectionOnStartup(false)
                .jsonMapper(new JacksonMcpJsonMapper(JSON))
                .requestBuilder(HttpRequest.newBuilder().header("Authorization", "Bearer synthetic-mcp-bearer"))
                .build();
        mcp = McpClient.sync(transport).requestTimeout(Duration.ofSeconds(10)).build();
        mcp.initialize();
    }

    @AfterEach
    void closeClientAndDisconnect() {
        if (mcp != null) mcp.close();
        clients.removeAuthorizedClient("google", OWNER);
        account.disconnect(OWNER);
    }

    @Test
    void returnsPersonalisedRecommendationsThroughTheMcpTransport() {
        when(api.get(eq("videos"), argThat(params -> "like".equals(params.get("myRating"))), eq(SESSION_TOKEN)))
                .thenReturn(json("""
                        {"items":[{"id":"AAAAAAAAAAA","snippet":{"title":"Java Programming Tutorial",
                        "description":"Learn Java fundamentals","tags":["java"],"categoryId":"27",
                        "channelId":"channel-a","channelTitle":"Learning Java"},"contentDetails":{"duration":"PT5M"}}]}
                        """));
        when(api.get(eq("subscriptions"), anyMap(), eq(SESSION_TOKEN))).thenReturn(json("{\"items\":[]}"));
        when(api.get(eq("playlists"), anyMap(), eq(SESSION_TOKEN))).thenReturn(json("{\"items\":[]}"));
        when(api.get(eq("search"), anyMap(), eq(SESSION_TOKEN))).thenReturn(json("""
                {"items":[{"id":{"videoId":"BBBBBBBBBBB"}}]}
                """));
        when(api.get(eq("videos"), argThat(params -> CANDIDATE_VIDEO.equals(params.get("id"))), eq(SESSION_TOKEN)))
                .thenReturn(json("""
                        {"items":[{"id":"BBBBBBBBBBB","snippet":{"title":"Java Programming Course",
                        "description":"A clear Java lesson","tags":["java"],"categoryId":"27",
                        "channelId":"channel-b","channelTitle":"Code School"},"contentDetails":{"duration":"PT8M"}}]}
                        """));

        var result = mcp.callTool(new McpSchema.CallToolRequest("personalised_video_recommendations",
                Map.of("topic", "Java programming", "maxResults", 5)));

        assertFalse(result.isError(), () -> "MCP recommendation failed: " + result.content());
        JsonNode response = result.structuredContent() == null
                ? json(((McpSchema.TextContent) result.content().getFirst()).text())
                : JSON.valueToTree(result.structuredContent());
        assertTrue(response.path("personalised").asBoolean());
        assertEquals(CANDIDATE_VIDEO, response.path("recommendations").get(0).path("videoId").asString());
        assertTrue(response.path("recommendations").get(0).path("profileSignals").toString().contains("term:java"));
        assertTrue(response.path("recommendations").get(0).path("profileSignalSources").toString().contains("liked videos"));
        assertTrue(response.path("disclosures").toString().contains("not watch history"));
        assertTrue(response.path("recommendations").get(0).path("profileSignals").toString().contains("topic:java"));
        assertTrue(response.path("disclosures").toString().contains("constrained candidate discovery"));
        verify(api).get(eq("search"), argThat(params -> "Java programming".equals(params.get("q"))), eq(SESSION_TOKEN));
    }

    @Test
    void explicitTopicKeepsRecommendationsOnTopicWhenAccountInterestsDiffer() {
        when(api.get(eq("videos"), argThat(params -> "like".equals(params.get("myRating"))), eq(SESSION_TOKEN)))
                .thenReturn(json("""
                        {"items":[{"id":"AAAAAAAAAAA","snippet":{"title":"Hindi movie explained",
                        "description":"full story and ending","tags":["movies"],"categoryId":"1",
                        "channelId":"movie-channel","channelTitle":"Movie channel"}}]}
                        """));
        when(api.get(eq("subscriptions"), anyMap(), eq(SESSION_TOKEN))).thenReturn(json("{\"items\":[]}"));
        when(api.get(eq("playlists"), anyMap(), eq(SESSION_TOKEN))).thenReturn(json("{\"items\":[]}"));
        when(api.get(eq("search"), argThat(params -> "Java programming for beginners".equals(params.get("q"))), eq(SESSION_TOKEN)))
                .thenReturn(json("""
                        {"items":[{"id":{"videoId":"BBBBBBBBBBB"}},{"id":{"videoId":"CCCCCCCCCCC"}}]}
                        """));
        when(api.get(eq("videos"), argThat(params -> "BBBBBBBBBBB,CCCCCCCCCCC".equals(params.get("id"))), eq(SESSION_TOKEN)))
                .thenReturn(json("""
                        {"items":[
                        {"id":"BBBBBBBBBBB","snippet":{"title":"Java Programming for Beginners",
                        "description":"Learn Java programming step by step","tags":["java"],"categoryId":"27",
                        "channelId":"java-channel","channelTitle":"Java Academy"}},
                        {"id":"CCCCCCCCCCC","snippet":{"title":"Hindi movie explained",
                        "description":"full story and ending","tags":["movies"],"categoryId":"1",
                        "channelId":"movie-channel","channelTitle":"Movie channel"}}
                        ]}
                        """));

        var result = mcp.callTool(new McpSchema.CallToolRequest("personalised_video_recommendations",
                Map.of("topic", "Java programming for beginners", "maxResults", 5)));

        assertFalse(result.isError(), () -> "MCP recommendation failed: " + result.content());
        JsonNode response = result.structuredContent() == null
                ? json(((McpSchema.TextContent) result.content().getFirst()).text())
                : JSON.valueToTree(result.structuredContent());
        assertTrue(response.path("personalised").asBoolean());
        assertEquals(1, response.path("recommendations").size());
        assertEquals("BBBBBBBBBBB", response.path("recommendations").get(0).path("videoId").asString());
        assertTrue(response.path("recommendations").get(0).path("profileSignals").toString().contains("topic:java"));
        verify(api).get(eq("search"), argThat(params ->
                "Java programming for beginners".equals(params.get("q"))), eq(SESSION_TOKEN));
    }

    private static JsonNode json(String value) {
        return JSON.readTree(value);
    }
}
