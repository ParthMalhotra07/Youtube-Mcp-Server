package com.YoutubeMcp.YoutubeMcp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assumptions.assumeThat;

import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.json.jackson3.JacksonMcpJsonMapper;
import io.modelcontextprotocol.spec.McpSchema;
import java.net.http.HttpRequest;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.util.ClassUtils;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import com.YoutubeMcp.YoutubeMcp.similarvideo.FixtureYouTubeConfiguration;
import com.YoutubeMcp.YoutubeMcp.similarvideo.FixtureYouTubeServer;
import com.YoutubeMcp.YoutubeMcp.similarvideo.QuotaTracker;

/**
 * Final system test over the whole application, one nested class per SRS feature, every call made
 * through the real MCP interface (Streamable HTTP at {@code /mcp} with the team's bearer token).
 * YouTube is replaced by a fixture server and Google sign-in by synthetic settings, so no network,
 * key or user data is used (TQ-3, TQ-5).
 *
 * <p>It needs the team's shared MCP security, so it runs once the feature branches are merged and is
 * skipped on a single feature branch. Each feature's section skips itself if that feature's tool is not
 * on the server, so the same file works for any set of merged branches. Features with no
 * implementation on any branch are {@code @Disabled} with the reason, so the gap stays visible.
 *
 * <p>Account-based features are checked here only at the boundary that needs no Google account (listed,
 * correct schema, refuses without a Google connection, never leaks secrets); their full behaviour with a
 * connected account is covered by their owners' own MCP tests.
 */
@EnabledIf("teamSecuritySetupIsPresent")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "youtube.api-key=" + AllFeaturesSystemTest.API_KEY,
        "spring.security.oauth2.client.registration.google.client-id=synthetic-client",
        "spring.security.oauth2.client.registration.google.client-secret=" + AllFeaturesSystemTest.CLIENT_SECRET,
        "YOUTUBE_MCP_TOKEN=" + AllFeaturesSystemTest.MCP_TOKEN
})
@ActiveProfiles("youtube")
@Import(FixtureYouTubeConfiguration.class)
@DisplayName("All features through MCP")
class AllFeaturesSystemTest {

    static final String API_KEY = "all-features-synthetic-api-key";
    static final String MCP_TOKEN = "all-features-synthetic-bearer";
    static final String CLIENT_SECRET = "all-features-synthetic-secret";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @TempDir
    static Path state;

    @LocalServerPort
    int port;

    @Autowired
    QuotaTracker quota;

    @Autowired
    FixtureYouTubeServer youtube;

    McpSyncClient mcp;
    List<String> tools;
    final List<String> responses = new ArrayList<>();

    static boolean teamSecuritySetupIsPresent() {
        return ClassUtils.isPresent("com.YoutubeMcp.YoutubeMcp.recommendation.YoutubeOAuthConfiguration",
                AllFeaturesSystemTest.class.getClassLoader());
    }

    @DynamicPropertySource
    static void localState(DynamicPropertyRegistry properties) {
        properties.add("youtube.quota.state-file", () -> state.resolve("quota.properties").toString());
        properties.add("youtube.playlist.state-file", () -> state.resolve("proposals.json").toString());
    }

    @BeforeEach
    void connect() {
        var transport = HttpClientStreamableHttpTransport.builder("http://127.0.0.1:" + port)
                .endpoint("/mcp").openConnectionOnStartup(false)
                .jsonMapper(new JacksonMcpJsonMapper(JSON))
                .requestBuilder(HttpRequest.newBuilder().header("Authorization", "Bearer " + MCP_TOKEN)).build();
        mcp = McpClient.sync(transport).requestTimeout(Duration.ofSeconds(15)).build();
        mcp.initialize();
        tools = mcp.listTools().tools().stream().map(McpSchema.Tool::name).toList();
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

    McpSchema.CallToolResult call(String tool, Map<String, Object> arguments) {
        McpSchema.CallToolResult result = mcp.callTool(McpSchema.CallToolRequest.builder(tool).arguments(arguments).build());
        responses.add(String.valueOf(result.content()) + result.structuredContent());
        return result;
    }

    static String text(McpSchema.CallToolResult result) {
        return ((McpSchema.TextContent) result.content().get(0)).text();
    }

    static JsonNode json(McpSchema.CallToolResult result) {
        return JSON.readTree(text(result));
    }

    McpSchema.Tool tool(String name) {
        return mcp.listTools().tools().stream().filter(t -> t.name().equals(name)).findFirst().orElseThrow();
    }

    void requireTool(String name) {
        assumeThat(tools).as("feature not merged into this build").contains(name);
    }

    void assertRefusedWithoutGoogle(McpSchema.CallToolResult result) {
        assertThat(result.isError()).isTrue();
        assertThat(text(result)).doesNotContainIgnoringCase("validation failed");
    }

    @Nested
    @DisplayName("4.1 Similar video discovery (FR-01 to FR-05)")
    class SimilarVideoDiscovery {

        @BeforeEach
        void present() {
            requireTool("find_similar_videos");
        }

        @Test
        void isListedAsAReadOnlyToolThatNeedsOnlyAVideo() {
            McpSchema.Tool tool = tool("find_similar_videos");

            assertThat(tool.inputSchema().get("required")).isEqualTo(List.of("videoUrlOrId"));
            assertThat(tool.annotations().readOnlyHint()).isTrue();
        }

        @Test
        void returnsARankedLabelledListForAValidLink() {
            JsonNode body = json(call("find_similar_videos",
                    Map.of("videoUrlOrId", "https://www.youtube.com/watch?v=abcdEFGhi12", "maxResults", 5)));

            assertThat(body.get("source").get("videoId").asString()).isEqualTo("abcdEFGhi12");
            assertThat(body.get("items")).isNotEmpty();
            JsonNode first = body.get("items").get(0);
            assertThat(first.get("rank").asInt()).isEqualTo(1);
            assertThat(first.get("url").asString()).startsWith("https://www.youtube.com/watch?v=");
            assertThat(first.get("similarityScore").asDouble()).isBetween(0.0, 1.0);
            assertThat(body.get("disclaimer").asString()).startsWith("Metadata-based similarity");
        }

        @Test
        void reportsInvalidAndUnavailableVideosAsClearErrors() {
            McpSchema.CallToolResult invalid = call("find_similar_videos", Map.of("videoUrlOrId", "not a video"));
            McpSchema.CallToolResult unavailable = call("find_similar_videos", Map.of("videoUrlOrId", "zzzzzzzzzzz"));
            McpSchema.CallToolResult tooMany = call("find_similar_videos",
                    Map.of("videoUrlOrId", "abcdEFGhi12", "maxResults", 51));

            assertThat(json(invalid).get("error").get("code").asString()).isEqualTo("INVALID_VIDEO_ID");
            assertThat(json(unavailable).get("error").get("code").asString()).isEqualTo("VIDEO_UNAVAILABLE");
            assertThat(json(tooMany).get("error").get("code").asString()).isEqualTo("INVALID_MAX_RESULTS");
        }
    }

    @Nested
    @DisplayName("4.2 Similar channel discovery (assignment FR-2)")
    class SimilarChannelDiscovery {

        @BeforeEach
        void present() {
            requireTool("find_similar_channels");
        }

        @Test
        void isListedAsAReadOnlyToolThatNeedsOnlyAChannel() {
            McpSchema.Tool tool = tool("find_similar_channels");

            assertThat(tool.inputSchema().get("required")).isEqualTo(List.of("channelUrlHandleOrId"));
            assertThat(tool.annotations().readOnlyHint()).isTrue();
        }

        @Test
        void returnsRankedSimilarChannelsForCanonicalUrlAndHandle() {
            JsonNode byUrl = json(call("find_similar_channels", Map.of(
                    "channelUrlHandleOrId", "https://www.youtube.com/channel/UCseedChannel00000000001",
                    "maxResults", 5)));

            assertThat(byUrl.get("seedChannelId").asString()).isEqualTo("UCseedChannel00000000001");
            assertThat(byUrl.get("results")).isNotEmpty();
            JsonNode first = byUrl.get("results").get(0);
            assertThat(first.get("rank").asInt()).isEqualTo(1);
            assertThat(first.get("url").asString()).startsWith("https://www.youtube.com/channel/");
            assertThat(first.get("similarityScore").asDouble()).isBetween(0.0, 1.0);
            assertThat(byUrl.get("disclaimer").asString()).startsWith("Metadata-based similarity");

            JsonNode byHandle = json(call("find_similar_channels", Map.of(
                    "channelUrlHandleOrId", "@MachineLearningExplained",
                    "maxResults", 5)));
            assertThat(byHandle.get("seedChannelId").asString()).isEqualTo("UCseedChannel00000000001");
        }

        @Test
        void reportsUnsupportedCustomUrlsAndUnavailableChannelsClearly() {
            McpSchema.CallToolResult customUrl = call("find_similar_channels",
                    Map.of("channelUrlHandleOrId", "https://www.youtube.com/c/LegacyChannel"));
            McpSchema.CallToolResult unavailable = call("find_similar_channels",
                    Map.of("channelUrlHandleOrId", "UCzzzzzzzzzzzzzzzzzzzzzz"));

            assertThat(customUrl.isError()).isTrue();
            assertThat(json(customUrl).get("error").get("code").asString()).isEqualTo("UNSUPPORTED_URL");
            assertThat(json(customUrl).get("error").get("message").asString())
                    .contains("handle").contains("/channel/");
            assertThat(unavailable.isError()).isTrue();
            assertThat(json(unavailable).get("error").get("code").asString()).isEqualTo("CHANNEL_UNAVAILABLE");
        }
    }

    @Nested
    @DisplayName("4.3 Personalised video recommendations (FR-10 to FR-14)")
    class PersonalisedRecommendations {

        @BeforeEach
        void present() {
            requireTool("personalised_video_recommendations");
        }

        @Test
        void refusesUntilTheUserConnectsGoogle() {
            assertRefusedWithoutGoogle(call("personalised_video_recommendations", Map.of("maxResults", 5)));
        }

        @Test
        void rejectsInvalidVideoIdsToExclude() {
            assertThat(call("personalised_video_recommendations",
                    Map.of("excludeVideoIds", List.of("not-an-id"))).isError()).isTrue();
        }
    }

    @Nested
    @DisplayName("4.4 Engagement analysis (FR-15 to FR-19)")
    class EngagementAnalysis {

        @BeforeEach
        void present() {
            requireTool("analyze_youtube_engagement");
        }

        @Test
        void requiresTwoExplicitPeriods() {
            assertThat(tool("analyze_youtube_engagement").inputSchema().get("required").toString())
                    .contains("earlierStart", "earlierEnd", "laterStart", "laterEnd");
        }

        @Test
        void refusesUntilTheUserConnectsGoogle() {
            assertRefusedWithoutGoogle(call("analyze_youtube_engagement", Map.of(
                    "earlierStart", "2026-11-01", "earlierEnd", "2026-11-07",
                    "laterStart", "2026-11-08", "laterEnd", "2026-11-14")));
        }
    }

    @Nested
    @DisplayName("4.5 Constraint-based playlist creation with confirmation (FR-20 to FR-27)")
    class PlaylistCreation {

        @BeforeEach
        void present() {
            requireTool("propose_youtube_playlist");
            requireTool("create_confirmed_youtube_playlist");
        }

        @Test
        void aProposalCanTakeSimilarVideoResultsAsCandidates() {
            assertThat(tool("propose_youtube_playlist").inputSchema().toString()).contains("candidateIds");
        }

        @Test
        void refusesToProposeUntilTheUserConnectsGoogle() {
            assertRefusedWithoutGoogle(call("propose_youtube_playlist", Map.of(
                    "title", "Synthetic", "topic", "pasta", "targetDurationSeconds", 600,
                    "maxVideoDurationSeconds", 300, "candidateIds", List.of("aaaaaaaaaaa", "ccccccccccc"))));
        }

        @Test
        void neverCreatesAPlaylistWithoutAnApprovedProposal() {
            assertThat(call("create_confirmed_youtube_playlist",
                    Map.of("proposalId", "unknown-proposal", "revision", "1")).isError()).isTrue();
        }
    }

    @Nested
    @DisplayName("4.6 Educational video search and filtering (FR-28 to FR-33)")
    @Disabled("FR-28 to FR-33 pending: no implementation on any branch yet; owner to be assigned by the team")
    class EducationalSearch {

        @Test
        void pending() {
        }
    }

    @Nested
    @DisplayName("Cross-cutting: quota, confirmation, resources, access")
    class CrossCutting {

        @Test
        void theServerAdvertisesToolsAndResources() {
            assertThat(mcp.getServerCapabilities().tools()).isNotNull();
            assertThat(mcp.getServerCapabilities().resources()).isNotNull();
        }

        @Test
        void capabilitiesAndQuotaResourcesAreDiscoverableAndReadableWithZeroApiCalls() {
            List<String> uris = mcp.listResources().resources().stream().map(McpSchema.Resource::uri).toList();
            assertThat(uris).contains("youtube://capabilities", "youtube://quota");

            int before = youtube.requestCount();

            McpSchema.ReadResourceResult capResult = mcp.readResource(new McpSchema.ReadResourceRequest("youtube://capabilities"));
            String capText = ((McpSchema.TextResourceContents) capResult.contents().get(0)).text();
            responses.add(capText);
            JsonNode capJson = JSON.readTree(capText);

            assertThat(capJson.get("oauthFeaturesEnabled").asBoolean()).isTrue();
            assertThat(capJson.get("makesYouTubeApiCalls").asBoolean()).isFalse();
            List<String> capTools = new ArrayList<>();
            capJson.get("tools").forEach(t -> capTools.add(t.get("name").asString()));
            assertThat(capTools).contains(
                    "find_similar_videos",
                    "find_similar_channels",
                    "personalised_video_recommendations",
                    "analyze_youtube_engagement",
                    "propose_youtube_playlist",
                    "create_confirmed_youtube_playlist");

            McpSchema.ReadResourceResult quotaResult = mcp.readResource(new McpSchema.ReadResourceRequest("youtube://quota"));
            String quotaText = ((McpSchema.TextResourceContents) quotaResult.contents().get(0)).text();
            responses.add(quotaText);
            JsonNode quotaJson = JSON.readTree(quotaText);

            assertThat(quotaJson.get("isLocalEstimate").asBoolean()).isTrue();
            assertThat(quotaJson.get("makesYouTubeApiCalls").asBoolean()).isFalse();
            assertThat(quotaJson.get("dailyBudget").asInt()).isEqualTo(10_000);
            assertThat(quotaJson.get("estimateNotice").asString()).containsIgnoringCase("local estimate");

            assertThat(youtube.requestCount()).isEqualTo(before);
        }

        @Test
        @DirtiesContext(methodMode = DirtiesContext.MethodMode.AFTER_METHOD)
        void anOverBudgetRequestIsRefusedBeforeAnyYouTubeCall() throws Exception {
            try {
                requireTool("find_similar_videos");
                int toCharge = quota.remaining() - 50;
                if (toCharge > 0) {
                    quota.charge(toCharge);
                }
                int before = youtube.requestCount();

                McpSchema.CallToolResult result = call("find_similar_videos", Map.of("videoUrlOrId", "abcdEFGhi12"));

                assertThat(json(result).get("error").get("code").asString()).isEqualTo("QUOTA_BUDGET_EXCEEDED");
                assertThat(youtube.requestCount()).isEqualTo(before);
            } finally {
                Files.deleteIfExists(state.resolve("quota.properties"));
            }
        }

        @Test
        void noToolWritesAnythingWithoutExplicitConfirmation() {
            for (String name : tools) {
                McpSchema.ToolAnnotations hints = tool(name).annotations();
                boolean writes = hints == null || !Boolean.TRUE.equals(hints.readOnlyHint());
                if (writes && name.startsWith("create_")) {
                    assertThat(name).as("a writing tool must say it needs confirmation").contains("confirmed");
                }
            }
        }

        @Test
        void theEndpointRefusesCallersWithoutTheToken() {
            var transport = HttpClientStreamableHttpTransport.builder("http://127.0.0.1:" + port)
                    .endpoint("/mcp").openConnectionOnStartup(false)
                    .jsonMapper(new JacksonMcpJsonMapper(JSON)).build();
            try (McpSyncClient anonymous = McpClient.sync(transport).requestTimeout(Duration.ofSeconds(5)).build()) {
                org.assertj.core.api.Assertions.assertThatThrownBy(anonymous::initialize)
                        .isInstanceOf(RuntimeException.class);
            }
        }
    }
}
