package com.YoutubeMcp.YoutubeMcp.similarvideo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.ExpectedCount.manyTimes;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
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
import java.util.function.Supplier;
import java.util.stream.Stream;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.ResponseCreator;
import org.springframework.web.client.RestClient;

/**
 * NFR-SEC01 and NFR-SEC02: with the real credentials setup, the API key travels only in the request
 * header. It never appears in a request URL, in any tool response (success or any failure), or in any
 * log line.
 */
@ExtendWith(OutputCaptureExtension.class)
class KeyNeverLeaksTest {

    /** Made up, built at runtime so it is not a literal the secret scan could mistake for a real key. */
    private static final String KEY = String.join("-", "LEAK", "CHECK", "VALUE", "7f3a9c");

    private static String fixture(String name) {
        try {
            return new ClassPathResource("fixtures/" + name + ".json").getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static ResponseCreator googleError(HttpStatus status, String fixtureName) {
        return withStatus(status).contentType(MediaType.APPLICATION_JSON).body(fixture(fixtureName));
    }

    static Stream<Arguments> everyKindOfAnswer() {
        return Stream.of(
                Arguments.of("success", (Supplier<ResponseCreator>) () -> withSuccess(fixture("videos_ok"), MediaType.APPLICATION_JSON)),
                Arguments.of("unavailable", (Supplier<ResponseCreator>) () -> withSuccess(fixture("videos_empty"), MediaType.APPLICATION_JSON)),
                Arguments.of("invalid key", (Supplier<ResponseCreator>) () -> googleError(HttpStatus.BAD_REQUEST, "key_invalid")),
                Arguments.of("quota", (Supplier<ResponseCreator>) () -> googleError(HttpStatus.FORBIDDEN, "quota_exceeded")),
                Arguments.of("forbidden", (Supplier<ResponseCreator>) () -> googleError(HttpStatus.FORBIDDEN, "forbidden")),
                Arguments.of("rate limited", (Supplier<ResponseCreator>) () -> withStatus(HttpStatus.TOO_MANY_REQUESTS)),
                Arguments.of("outage", (Supplier<ResponseCreator>) () -> withStatus(HttpStatus.BAD_GATEWAY).body("<html>")),
                Arguments.of("malformed", (Supplier<ResponseCreator>) () -> withSuccess("not json", MediaType.APPLICATION_JSON)),
                Arguments.of("timeout", (Supplier<ResponseCreator>) () -> withException(new SocketTimeoutException("read timed out"))));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("everyKindOfAnswer")
    void theKeyIsOnlyEverInTheRequestHeader(String scenario, Supplier<ResponseCreator> answer, CapturedOutput output) {
        SimilarVideoConfiguration configuration = new SimilarVideoConfiguration();
        YouTubeCredentials credentials = configuration.youTubeCredentials(new YouTubeProperties(KEY, null, null));
        RestClient.Builder builder = RestClient.builder().baseUrl(YouTubeApiProvider.BASE_URL)
                .requestInterceptor(new CredentialsInterceptor(credentials));
        MockRestServiceServer youtube = MockRestServiceServer.bindTo(builder).build();
        youtube.expect(manyTimes(), requestTo(Matchers.allOf(Matchers.startsWith(YouTubeApiProvider.BASE_URL),
                        Matchers.not(Matchers.containsString(KEY)))))
                .andExpect(header("x-goog-api-key", KEY))
                .andRespond(request -> answer.get().createResponse(request));
        QuotaTracker quota = new QuotaTracker(10_000, Clock.systemUTC());
        YouTubeProvider provider = new CachingYouTubeProvider(new RetryingYouTubeProvider(
                new QuotaTrackingProvider(new YouTubeApiProvider(builder.build()), quota), d -> { }, () -> 0.5),
                new CacheProperties(null, null));
        SimilarVideoService service = new SimilarVideoService(provider, new CandidateService(provider, quota),
                new SimilarityScorer(ScoringWeights.DEFAULT), quota, new SimilarityProperties(null, null, null, null, null, null));

        McpSchema.CallToolResult result = new SimilarVideosTool(service).findSimilarVideos("abcdEFGhi12", 10);
        service.destroy();

        String response = ((McpSchema.TextContent) result.content().get(0)).text();
        assertThat(response).as("tool response for %s", scenario).doesNotContain(KEY);
        assertThat(output.getAll()).as("log output for %s", scenario).doesNotContain(KEY);
    }

    @Test
    void theCredentialsObjectsNeverPrintTheKey() {
        assertThat(new ApiKeyCredentials(KEY).toString()).doesNotContain(KEY);
        assertThat(new YouTubeProperties(KEY, null, null).toString()).doesNotContain(KEY);
    }
}
