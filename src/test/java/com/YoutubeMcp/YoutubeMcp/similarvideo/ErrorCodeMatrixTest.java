package com.YoutubeMcp.YoutubeMcp.similarvideo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.ExpectedCount.manyTimes;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.anything;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import io.modelcontextprotocol.spec.McpSchema;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.ResponseCreator;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Final pass (Day 8): every {@link ErrorCode} has at least one test that produces it through the full
 * real stack and the MCP tool. The {@code switch} below has no {@code default}, so adding a new error
 * code without a scenario here does not compile.
 */
class ErrorCodeMatrixTest {

    private static final String SOURCE_ID = "abcdEFGhi12";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    /** How one scenario sets up the stack and what it asks the tool. */
    private record Scenario(String input, Integer maxResults, ResponseCreator youtube, int budget, Duration timeLimit) {

        static Scenario input(String input) {
            return new Scenario(input, 10, ok("videos_ok"), 10_000, SimilarVideoService.RESPONSE_TIME_LIMIT);
        }

        static Scenario youtube(ResponseCreator answer) {
            return new Scenario(SOURCE_ID, 10, answer, 10_000, SimilarVideoService.RESPONSE_TIME_LIMIT);
        }
    }

    private static String fixture(String name) {
        try {
            return new ClassPathResource("fixtures/" + name + ".json").getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static ResponseCreator ok(String fixtureName) {
        return withSuccess(fixture(fixtureName), MediaType.APPLICATION_JSON);
    }

    private static ResponseCreator googleError(HttpStatus status, String reason) {
        return withStatus(status).contentType(MediaType.APPLICATION_JSON)
                .body("{\"error\":{\"code\":" + status.value() + ",\"errors\":[{\"reason\":\"" + reason + "\"}]}}");
    }

    private static Scenario scenarioFor(ErrorCode code) {
        return switch (code) {
            case EMPTY_INPUT -> Scenario.input("   ");
            case INPUT_TOO_LONG -> Scenario.input("https://www.youtube.com/watch?v=" + "x".repeat(3_000));
            case UNSUPPORTED_URL -> Scenario.input("https://evil.example/watch?v=" + SOURCE_ID);
            case INVALID_VIDEO_ID -> Scenario.input("abc");
            case INVALID_MAX_RESULTS -> new Scenario(SOURCE_ID, 51, ok("videos_ok"), 10_000,
                    SimilarVideoService.RESPONSE_TIME_LIMIT);
            case QUOTA_BUDGET_EXCEEDED -> new Scenario(SOURCE_ID, 10, ok("videos_ok"), 101,
                    SimilarVideoService.RESPONSE_TIME_LIMIT);
            case VIDEO_UNAVAILABLE -> Scenario.youtube(ok("videos_empty"));
            case QUOTA_EXCEEDED -> Scenario.youtube(googleError(HttpStatus.FORBIDDEN, "quotaExceeded"));
            case RATE_LIMITED -> Scenario.youtube(withStatus(HttpStatus.TOO_MANY_REQUESTS));
            case API_KEY_INVALID -> Scenario.youtube(googleError(HttpStatus.BAD_REQUEST, "keyInvalid"));
            case API_KEY_RESTRICTED -> Scenario.youtube(googleError(HttpStatus.FORBIDDEN, "ipRefererBlocked"));
            case API_NOT_ENABLED -> Scenario.youtube(googleError(HttpStatus.FORBIDDEN, "accessNotConfigured"));
            case AUTHENTICATION_FAILED -> Scenario.youtube(withStatus(HttpStatus.UNAUTHORIZED));
            case ACCESS_DENIED -> Scenario.youtube(googleError(HttpStatus.FORBIDDEN, "forbidden"));
            case BAD_REQUEST -> Scenario.youtube(googleError(HttpStatus.BAD_REQUEST, "badRequest"));
            case UPSTREAM_UNAVAILABLE -> Scenario.youtube(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
            case NETWORK_ERROR -> Scenario.youtube(withException(new IOException("connection reset")));
            case INVALID_RESPONSE -> Scenario.youtube(withSuccess("not json", MediaType.APPLICATION_JSON));
            case API_ERROR -> Scenario.youtube(withStatus(HttpStatus.I_AM_A_TEAPOT));
            case RESPONSE_TIMEOUT -> new Scenario(SOURCE_ID, 10, request -> {
                try {
                    Thread.sleep(3_000);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                return ok("videos_ok").createResponse(request);
            }, 10_000, Duration.ofMillis(150));
            case INTERNAL_ERROR -> Scenario.youtube(request -> {
                throw new IllegalStateException("a bug, not a YouTube failure");
            });
        };
    }

    private static McpSchema.CallToolResult run(Scenario scenario) {
        RestClient.Builder builder = RestClient.builder().baseUrl(YouTubeApiProvider.BASE_URL);
        MockRestServiceServer youtube = MockRestServiceServer.bindTo(builder).build();
        youtube.expect(manyTimes(), anything()).andRespond(scenario.youtube());
        QuotaTracker quota = new QuotaTracker(scenario.budget(), Clock.systemUTC());
        YouTubeProvider provider = new CachingYouTubeProvider(new RetryingYouTubeProvider(
                new QuotaTrackingProvider(new YouTubeApiProvider(builder.build()), quota), d -> { }, () -> 0.5),
                new CacheProperties(null, null));
        SimilarVideoService service = new SimilarVideoService(provider, new CandidateService(provider, quota),
                new SimilarityScorer(ScoringWeights.DEFAULT), quota,
                new SimilarityProperties(null, null, null, null, null, null), scenario.timeLimit());
        try {
            return new SimilarVideosTool(service).findSimilarVideos(scenario.input(), scenario.maxResults());
        } finally {
            service.destroy();
        }
    }

    @ParameterizedTest
    @EnumSource(ErrorCode.class)
    void everyErrorCodeIsReachableThroughTheToolWithItsOwnMessage(ErrorCode code) {
        McpSchema.CallToolResult result = run(scenarioFor(code));

        assertThat(result.isError()).as("%s should be an error result", code).isTrue();
        JsonNode error = JSON.readTree(((McpSchema.TextContent) result.content().get(0)).text()).get("error");
        assertThat(error.get("code").asString()).isEqualTo(code.name());
        assertThat(error.get("message").asString()).isEqualTo(code.message());
    }

    @Test
    void theScenariosCoverEveryCode() {
        Set<ErrorCode> covered = new HashSet<>();
        for (ErrorCode code : ErrorCode.values()) {
            if (scenarioFor(code) != null) {
                covered.add(code);
            }
        }

        assertThat(covered).isEqualTo(EnumSet.allOf(ErrorCode.class));
    }
}
