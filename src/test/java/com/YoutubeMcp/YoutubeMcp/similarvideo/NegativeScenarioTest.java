package com.YoutubeMcp.YoutubeMcp.similarvideo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.ExpectedCount.never;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.ExpectedCount.times;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import io.modelcontextprotocol.spec.McpSchema;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.SocketTimeoutException;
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
 * TQ-4 negative suite, FR-05 and NFR-Q02: every failure from the outside world ends as an MCP tool
 * result with the right error code, never as an exception.
 *
 * <p>The full real stack is used (HTTP client, retry, quota, cache, candidate search, scoring,
 * service, tool); only YouTube is replaced by a mock server playing recorded-style responses
 * (TQ-5: no network, no quota). Retries do not really wait.
 */
class NegativeScenarioTest {

    private static final String SOURCE_ID = "abcdEFGhi12";
    private static final String VIDEOS = YouTubeApiProvider.BASE_URL + "/videos";
    private static final String SEARCH = YouTubeApiProvider.BASE_URL + "/search";
    private static final int BUDGET = 10_000;
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private MockRestServiceServer youtube;
    private QuotaTracker quota;
    private SimilarVideoService service;
    private SimilarVideosTool tool;

    @BeforeEach
    void buildTheRealStack() {
        RestClient.Builder builder = RestClient.builder().baseUrl(YouTubeApiProvider.BASE_URL);
        youtube = MockRestServiceServer.bindTo(builder).build();
        quota = new QuotaTracker(BUDGET, Clock.systemUTC());
        YouTubeProvider charged = new QuotaTrackingProvider(new YouTubeApiProvider(builder.build()), quota);
        YouTubeProvider provider = new CachingYouTubeProvider(
                new RetryingYouTubeProvider(charged, delay -> { }, () -> 0.5), new CacheProperties(null, null));
        service = new SimilarVideoService(provider, new CandidateService(provider, quota),
                new SimilarityScorer(ScoringWeights.DEFAULT), quota, new SimilarityProperties(null, null, null, null, null, null));
        tool = new SimilarVideosTool(service);
    }

    @AfterEach
    void stop() {
        service.destroy();
    }

    private static String fixture(String name) {
        try {
            return new ClassPathResource("fixtures/" + name + ".json").getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static ResponseCreator ok(String body) {
        return withSuccess(body, MediaType.APPLICATION_JSON);
    }

    private static ResponseCreator googleError(HttpStatus status, String fixtureName) {
        return withStatus(status).contentType(MediaType.APPLICATION_JSON).body(fixture(fixtureName));
    }

    private void sourceRequestAnswers(ResponseCreator response, int expectedRequests) {
        youtube.expect(times(expectedRequests), requestTo(Matchers.startsWith(VIDEOS))).andRespond(response);
    }

    private void normalFlow() {
        youtube.expect(once(), requestTo(Matchers.startsWith(VIDEOS))).andRespond(ok(fixture("videos_ok")));
        youtube.expect(once(), requestTo(Matchers.startsWith(SEARCH))).andRespond(ok(fixture("search_ok")));
        youtube.expect(once(), requestTo(Matchers.startsWith(VIDEOS))).andRespond(ok(fixture("videos_batch")));
    }

    private McpSchema.CallToolResult callTool(String input) {
        return tool.findSimilarVideos(input, 10);
    }

    private static JsonNode body(McpSchema.CallToolResult result) {
        return JSON.readTree(((McpSchema.TextContent) result.content().get(0)).text());
    }

    private static String errorCode(McpSchema.CallToolResult result) {
        assertThat(result.isError()).as("expected an error result").isTrue();
        return body(result).get("error").get("code").asString();
    }

    @Test
    void theNormalFlowCostsExactly102Units() {
        normalFlow();

        McpSchema.CallToolResult result = callTool(SOURCE_ID);

        assertThat(result.isError()).isFalse();
        assertThat(quota.remaining()).isEqualTo(BUDGET - 102);
        youtube.verify();
    }

    @Test
    void aCacheHitMakesNoSecondApiCallAndNoSecondQuotaCharge() {
        normalFlow();
        callTool(SOURCE_ID);

        McpSchema.CallToolResult again = callTool(SOURCE_ID);

        assertThat(again.isError()).isFalse();
        assertThat(quota.remaining()).isEqualTo(BUDGET - 102);
        youtube.verify(); // exactly three requests in total
    }

    @Test
    void aSparseVideoWithNoTagsOrDescriptionStillWorks() {
        youtube.expect(once(), requestTo(Matchers.startsWith(VIDEOS))).andRespond(ok(fixture("videos_no_tags")));
        youtube.expect(once(), requestTo(Matchers.startsWith(SEARCH))).andRespond(ok(fixture("search_ok")));
        youtube.expect(once(), requestTo(Matchers.startsWith(VIDEOS))).andRespond(ok(fixture("videos_batch")));

        McpSchema.CallToolResult result = callTool(SOURCE_ID);

        assertThat(result.isError()).isFalse();
        assertThat(body(result).get("source").get("title").asString()).isEqualTo("Video Without Tags");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "abc", "abcdEFGhi1", "abcdEFGhi123", "abcd EFGhi1", "javascript:alert(1)",
            "https://evil.com/watch?v=abcdEFGhi12", "https://youtube.com@evil.com/watch?v=abcdEFGhi12",
            "https://www.youtube.com/watch?v=", "file:///etc/passwd"})
    void malformedInputIsRejectedWithoutAnyRequestToYoutube(String input) {
        youtube.expect(never(), requestTo(Matchers.anything()));

        McpSchema.CallToolResult result = callTool(input);

        assertThat(errorCode(result)).isIn("EMPTY_INPUT", "INVALID_VIDEO_ID", "UNSUPPORTED_URL");
        assertThat(quota.remaining()).isEqualTo(BUDGET);
        youtube.verify();
    }

    @Test
    void aPrivateOrDeletedVideoIsReportedAndRememberedBriefly() {
        sourceRequestAnswers(ok(fixture("videos_empty")), 1);

        assertThat(errorCode(callTool(SOURCE_ID))).isEqualTo("VIDEO_UNAVAILABLE");
        assertThat(errorCode(callTool(SOURCE_ID))).isEqualTo("VIDEO_UNAVAILABLE");

        youtube.verify(); // one request only: the second answer came from memory
        assertThat(quota.remaining()).isEqualTo(BUDGET - 1);
    }

    @Test
    void googlesQuotaExceededIsReportedAndNotRetried() {
        sourceRequestAnswers(googleError(HttpStatus.FORBIDDEN, "quota_exceeded"), 1);

        assertThat(errorCode(callTool(SOURCE_ID))).isEqualTo("QUOTA_EXCEEDED");
        youtube.verify();
    }

    @Test
    void rateLimitingIsRetriedTwiceThenReportedAndEveryAttemptIsCharged() {
        sourceRequestAnswers(withStatus(HttpStatus.TOO_MANY_REQUESTS), 3);

        assertThat(errorCode(callTool(SOURCE_ID))).isEqualTo("RATE_LIMITED");
        youtube.verify();
        assertThat(quota.remaining()).isEqualTo(BUDGET - 3);
    }

    @Test
    void aRateLimitThatClearsIsRecoveredByTheRetry() {
        youtube.expect(once(), requestTo(Matchers.startsWith(VIDEOS))).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
        normalFlow();

        assertThat(callTool(SOURCE_ID).isError()).isFalse();
        youtube.verify();
    }

    @Test
    void aYoutubeOutageIsRetriedThenReported() {
        sourceRequestAnswers(withStatus(HttpStatus.SERVICE_UNAVAILABLE).body("<html>down</html>"), 3);

        assertThat(errorCode(callTool(SOURCE_ID))).isEqualTo("UPSTREAM_UNAVAILABLE");
        youtube.verify();
    }

    @Test
    void aNetworkTimeoutIsReportedAndNotRetried() {
        sourceRequestAnswers(withException(new SocketTimeoutException("read timed out")), 1);

        assertThat(errorCode(callTool(SOURCE_ID))).isEqualTo("NETWORK_ERROR");
        youtube.verify();
    }

    @Test
    void aBrokenConnectionIsReported() {
        sourceRequestAnswers(withException(new IOException("connection reset")), 1);

        assertThat(errorCode(callTool(SOURCE_ID))).isEqualTo("NETWORK_ERROR");
    }

    @ParameterizedTest
    @ValueSource(strings = {"not json at all", "{}", "{\"items\": \"nope\"}", "{\"items\": [42]}", "[1, 2, 3]"})
    void malformedJsonIsReportedAsAnInvalidResponse(String body) {
        sourceRequestAnswers(ok(body), 1);

        assertThat(errorCode(callTool(SOURCE_ID))).isEqualTo("INVALID_RESPONSE");
    }

    @Test
    void anInvalidKeyIsReportedForTheAdministrator() {
        sourceRequestAnswers(googleError(HttpStatus.BAD_REQUEST, "key_invalid"), 1);

        McpSchema.CallToolResult result = callTool(SOURCE_ID);

        assertThat(errorCode(result)).isEqualTo("API_KEY_INVALID");
        assertThat(body(result).get("error").get("message").asString()).contains("administrator");
    }

    @Test
    void aFailureDuringTheSearchIsReportedEvenThoughTheSourceWorked() {
        youtube.expect(once(), requestTo(Matchers.startsWith(VIDEOS))).andRespond(ok(fixture("videos_ok")));
        youtube.expect(times(3), requestTo(Matchers.startsWith(SEARCH))).andRespond(withStatus(HttpStatus.BAD_GATEWAY));

        assertThat(errorCode(callTool(SOURCE_ID))).isEqualTo("UPSTREAM_UNAVAILABLE");
        youtube.verify();
    }

    @Test
    void candidatesThatVanishBetweenSearchAndFetchAreSkippedWithANotice() {
        normalFlow(); // the batch fixture lacks bbbbbbbbbbb and has one item without metadata

        JsonNode body = body(callTool(SOURCE_ID));

        assertThat(body.get("notices").toString()).contains("unavailable and skipped");
    }

    @Test
    void anEmptyBudgetRefusesTheRequestBeforeAnyCall() {
        youtube.expect(never(), requestTo(Matchers.anything()));
        quota.charge(BUDGET - 101); // 101 left, the request needs 102

        assertThat(errorCode(callTool(SOURCE_ID))).isEqualTo("QUOTA_BUDGET_EXCEEDED");
        youtube.verify();
    }
}
