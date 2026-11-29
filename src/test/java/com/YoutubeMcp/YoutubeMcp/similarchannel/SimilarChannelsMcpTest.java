package com.YoutubeMcp.YoutubeMcp.similarchannel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.ExpectedCount.never;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.ExpectedCount.times;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.YoutubeMcp.YoutubeMcp.similarvideo.CacheProperties;
import com.YoutubeMcp.YoutubeMcp.similarvideo.QuotaTracker;
import io.modelcontextprotocol.spec.McpSchema;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.ResponseCreator;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Full mocked stack tests for FR-2 ({@code find_similar_channels}) through {@link SimilarChannelsTool}.
 */
class SimilarChannelsMcpTest {

    private static final String SEED_ID = "UCseedChannel00000000001";
    private static final String CHANNELS_URL = YouTubeChannelApiProvider.BASE_URL + "/channels";
    private static final String SEARCH_URL = YouTubeChannelApiProvider.BASE_URL + "/search";
    private static final int BUDGET = 10_000;
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private MockRestServiceServer youtube;
    private QuotaTracker quota;
    private SimilarChannelService service;
    private SimilarChannelsTool tool;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl(YouTubeChannelApiProvider.BASE_URL);
        youtube = MockRestServiceServer.bindTo(builder).build();
        quota = new QuotaTracker(BUDGET, Clock.systemUTC());
        ChannelProvider charged = new QuotaTrackingChannelProvider(new YouTubeChannelApiProvider(builder.build()), quota);
        ChannelProvider provider = new CachingChannelProvider(
                new RetryingChannelProvider(charged, d -> {}, () -> 0.5),
                new CacheProperties(null, null));
        service = new SimilarChannelService(provider, quota);
        tool = new SimilarChannelsTool(service);
    }

    @AfterEach
    void tearDown() {
        service.destroy();
    }

    private static String fixture(String path) {
        try {
            return new ClassPathResource("fixtures/" + path).getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static ResponseCreator ok(String body) {
        return withSuccess(body, MediaType.APPLICATION_JSON);
    }

    private void expectNormalFlowById() {
        youtube.expect(once(), requestTo(Matchers.allOf(
                Matchers.startsWith(CHANNELS_URL), Matchers.containsString("id=" + SEED_ID))))
                .andRespond(ok(fixture("channel/channel_seed.json")));
        youtube.expect(once(), requestTo(Matchers.allOf(
                Matchers.startsWith(SEARCH_URL), Matchers.containsString("type=channel"))))
                .andRespond(ok(fixture("channel/channel_search.json")));
        youtube.expect(once(), requestTo(Matchers.allOf(
                Matchers.startsWith(CHANNELS_URL), Matchers.containsString("UCcandidate"))))
                .andRespond(ok(fixture("channel/channel_batch.json")));
    }

    private static JsonNode body(McpSchema.CallToolResult result) {
        return JSON.readTree(((McpSchema.TextContent) result.content().get(0)).text());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            SEED_ID,
            "https://www.youtube.com/channel/" + SEED_ID,
            "https://m.youtube.com/channel/" + SEED_ID + "/videos"
    })
    void acceptsChannelIdAndCanonicalUrlForms(String input) {
        expectNormalFlowById();

        McpSchema.CallToolResult result = tool.findSimilarChannels(input, 10);

        assertThat(result.isError()).isFalse();
        JsonNode json = body(result);
        assertThat(json.get("seedChannelId").asString()).isEqualTo(SEED_ID);
        assertThat(json.get("seedChannelUrl").asString()).isEqualTo("https://www.youtube.com/channel/" + SEED_ID);
        assertThat(json.get("results")).hasSize(3);
        // AI for Everyone matches both ML/AI text, Technology topic, US country, and en language
        assertThat(json.get("results").get(0).get("channelId").asString()).isEqualTo("UCcandidate0000000000001");
        assertThat(json.get("results").get(0).get("rank").asInt()).isEqualTo(1);
        assertThat(json.get("results").get(0).get("url").asString())
                .isEqualTo("https://www.youtube.com/channel/UCcandidate0000000000001");
        assertThat(json.get("results").get(0).get("similarityScore").asDouble())
                .isGreaterThan(json.get("results").get(2).get("similarityScore").asDouble());
        assertThat(quota.remaining()).isEqualTo(BUDGET - 102);
        youtube.verify();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "@MachineLearningExplained",
            "https://www.youtube.com/@MachineLearningExplained",
            "https://youtube.com/@MachineLearningExplained/playlists"
    })
    void resolvesHandlesViaForHandleParameter(String input) {
        youtube.expect(once(), requestTo(Matchers.allOf(
                Matchers.startsWith(CHANNELS_URL), Matchers.containsString("forHandle="))))
                .andRespond(ok(fixture("channel/channel_seed.json")));
        youtube.expect(once(), requestTo(Matchers.startsWith(SEARCH_URL)))
                .andRespond(ok(fixture("channel/channel_search.json")));
        youtube.expect(once(), requestTo(Matchers.startsWith(CHANNELS_URL)))
                .andRespond(ok(fixture("channel/channel_batch.json")));

        McpSchema.CallToolResult result = tool.findSimilarChannels(input, 5);

        assertThat(result.isError()).isFalse();
        assertThat(body(result).get("seedChannelId").asString()).isEqualTo(SEED_ID);
        assertThat(quota.remaining()).isEqualTo(BUDGET - 102);
        youtube.verify();
    }

    @Test
    void repeatedCallHitsCacheWithZeroAdditionalQuota() {
        expectNormalFlowById();
        assertThat(tool.findSimilarChannels(SEED_ID, 10).isError()).isFalse();
        assertThat(quota.remaining()).isEqualTo(BUDGET - 102);

        McpSchema.CallToolResult second = tool.findSimilarChannels("https://www.youtube.com/channel/" + SEED_ID, 10);
        assertThat(second.isError()).isFalse();
        assertThat(quota.remaining()).isEqualTo(BUDGET - 102);
        youtube.verify();
    }

    @Test
    void excludesSeedChannelAndDeduplicatesRepeatedCandidates() {
        String searchWithSeedAndDuplicates = """
                {"items":[
                  {"id":{"channelId":"UCseedChannel00000000001"}},
                  {"id":{"channelId":"UCcandidate0000000000001"}},
                  {"id":{"channelId":"UCcandidate0000000000001"}},
                  {"id":{"channelId":"UCcandidate0000000000002"}}
                ]}
                """;
        youtube.expect(once(), requestTo(Matchers.startsWith(CHANNELS_URL)))
                .andRespond(ok(fixture("channel/channel_seed.json")));
        youtube.expect(once(), requestTo(Matchers.startsWith(SEARCH_URL)))
                .andRespond(ok(searchWithSeedAndDuplicates));
        youtube.expect(once(), requestTo(Matchers.startsWith(CHANNELS_URL)))
                .andRespond(ok(fixture("channel/channel_batch.json")));

        JsonNode json = body(tool.findSimilarChannels(SEED_ID, 10));
        assertThat(json.get("results")).hasSize(2);
        for (JsonNode item : json.get("results")) {
            assertThat(item.get("channelId").asString()).isNotEqualTo(SEED_ID);
        }
        youtube.verify();
    }

    @Test
    void handlesSparseMetadataWithoutError() {
        String sparseSeed = """
                {"items":[{"id":"UCseedChannel00000000001","snippet":{"title":"Minimal Channel"}}]}
                """;
        String sparseBatch = """
                {"items":[{"id":"UCcandidate0000000000001","snippet":{"title":"Another Minimal Channel"}}]}
                """;
        youtube.expect(once(), requestTo(Matchers.startsWith(CHANNELS_URL))).andRespond(ok(sparseSeed));
        youtube.expect(once(), requestTo(Matchers.startsWith(SEARCH_URL)))
                .andRespond(ok(fixture("channel/channel_search.json")));
        youtube.expect(once(), requestTo(Matchers.startsWith(CHANNELS_URL))).andRespond(ok(sparseBatch));

        McpSchema.CallToolResult result = tool.findSimilarChannels(SEED_ID, 10);

        assertThat(result.isError()).isFalse();
        JsonNode json = body(result);
        assertThat(json.get("results")).hasSize(1);
        assertThat(json.get("notices").toString()).contains("unavailable and skipped");
    }

    @Test
    void rejectsUnsupportedCustomUrlsWithoutCallingYoutube() {
        youtube.expect(never(), requestTo(Matchers.anything()));

        McpSchema.CallToolResult result = tool.findSimilarChannels("https://www.youtube.com/c/SomeLegacyChannel", 10);

        assertThat(result.isError()).isTrue();
        JsonNode err = body(result).get("error");
        assertThat(err.get("code").asString()).isEqualTo("UNSUPPORTED_URL");
        assertThat(err.get("message").asString()).contains("handle").contains("/channel/");
        assertThat(quota.remaining()).isEqualTo(BUDGET);
        youtube.verify();
    }

    @Test
    void handlesUnavailableChannelAndRemembersItBriefly() {
        youtube.expect(once(), requestTo(Matchers.startsWith(CHANNELS_URL)))
                .andRespond(ok(fixture("channel/channel_empty.json")));

        McpSchema.CallToolResult first = tool.findSimilarChannels(SEED_ID, 10);
        McpSchema.CallToolResult second = tool.findSimilarChannels(SEED_ID, 10);

        assertThat(first.isError()).isTrue();
        assertThat(body(first).get("error").get("code").asString()).isEqualTo("CHANNEL_UNAVAILABLE");
        assertThat(second.isError()).isTrue();
        assertThat(body(second).get("error").get("code").asString()).isEqualTo("CHANNEL_UNAVAILABLE");
        assertThat(quota.remaining()).isEqualTo(BUDGET - 1);
        youtube.verify();
    }

    @Test
    void handlesQuotaExceededFromYoutubeAndRejectsOverLocalBudgetBeforeCall() {
        youtube.expect(once(), requestTo(Matchers.startsWith(CHANNELS_URL)))
                .andRespond(withStatus(HttpStatus.FORBIDDEN).contentType(MediaType.APPLICATION_JSON)
                        .body(fixture("quota_exceeded.json")));

        McpSchema.CallToolResult apiQuota = tool.findSimilarChannels(SEED_ID, 10);
        assertThat(body(apiQuota).get("error").get("code").asString()).isEqualTo("QUOTA_EXCEEDED");
        youtube.verify();

        quota.charge(quota.remaining() - 305); // 306 covers the full workflow with retries
        McpSchema.CallToolResult localBudget = tool.findSimilarChannels("UCaaaaaaaaaaaaaaaaaaaaaa", 10);
        assertThat(body(localBudget).get("error").get("code").asString()).isEqualTo("QUOTA_BUDGET_EXCEEDED");
        youtube.verify();
    }

    @Test
    void resolvesLegacyUsernameThroughTheOfficialFilterAndCachesTheResult() {
        youtube.expect(once(), requestTo(Matchers.startsWith(CHANNELS_URL)))
                .andExpect(queryParam("forUsername", "OldChannel"))
                .andRespond(ok(fixture("channel/channel_seed.json")));
        youtube.expect(once(), requestTo(Matchers.startsWith(SEARCH_URL)))
                .andRespond(ok(fixture("channel/channel_empty.json")));

        for (int attempt = 0; attempt < 2; attempt++) {
            var response = tool.findSimilarChannels("https://www.youtube.com/user/OldChannel", 10);
            assertThat(response.isError()).isFalse();
            assertThat(body(response).get("seedChannelId").asString()).isEqualTo(SEED_ID);
        }
        assertThat(quota.remaining()).isEqualTo(BUDGET - 101);
        youtube.verify();
    }

    @Test
    void retriesTransientRateLimitsAndChargesEachAttempt() {
        youtube.expect(times(3), requestTo(Matchers.startsWith(CHANNELS_URL)))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));

        McpSchema.CallToolResult result = tool.findSimilarChannels(SEED_ID, 10);

        assertThat(result.isError()).isTrue();
        assertThat(body(result).get("error").get("code").asString()).isEqualTo("RATE_LIMITED");
        assertThat(quota.remaining()).isEqualTo(BUDGET - 3);
        youtube.verify();
    }

    @Test
    void sanitizesControlAndInvisibleCharactersInChannelMetadata() {
        String dirtySeed = """
                {"items":[{"id":"UCseedChannel00000000001","snippet":{"title":"ML\\u202E\\nChannel","description":"desc\\u0000here"}}]}
                """;
        youtube.expect(once(), requestTo(Matchers.startsWith(CHANNELS_URL))).andRespond(ok(dirtySeed));
        youtube.expect(once(), requestTo(Matchers.startsWith(SEARCH_URL)))
                .andRespond(ok(fixture("channel/channel_empty.json")));

        JsonNode json = body(tool.findSimilarChannels(SEED_ID, 10));
        assertThat(json.get("seedChannelTitle").asString()).isEqualTo("ML Channel");
        assertThat(json.get("untrustedFields").toString()).contains("seedChannelTitle");
    }
}

