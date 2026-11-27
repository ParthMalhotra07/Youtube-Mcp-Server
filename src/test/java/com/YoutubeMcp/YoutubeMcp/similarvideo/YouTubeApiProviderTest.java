package com.YoutubeMcp.YoutubeMcp.similarvideo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.SocketTimeoutException;
import java.time.Duration;
import java.time.Instant;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.ResponseCreator;
import org.springframework.web.client.RestClient;

/** Provider tests use recorded-style fixtures only: no network and no quota (TQ-5). */
class YouTubeApiProviderTest {

    private static final String ID = "abcdEFGhi12";

    private MockRestServiceServer server;
    private YouTubeApiProvider provider;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl(YouTubeApiProvider.BASE_URL);
        server = MockRestServiceServer.bindTo(builder).build();
        provider = new YouTubeApiProvider(builder.build());
    }

    private static String fixture(String name) {
        try {
            return new ClassPathResource("fixtures/" + name + ".json").getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static ResponseCreator json(HttpStatus status, String fixtureName) {
        return withStatus(status).contentType(MediaType.APPLICATION_JSON).body(fixture(fixtureName));
    }

    private void respondWith(ResponseCreator response) {
        server.expect(requestTo(Matchers.startsWith(YouTubeApiProvider.BASE_URL + "/videos")))
                .andRespond(response);
    }

    private YouTubeApiException thrownBy() {
        Throwable thrown = org.assertj.core.api.Assertions.catchThrowable(() -> provider.getVideo(ID));
        assertThat(thrown).isInstanceOf(YouTubeApiException.class);
        return (YouTubeApiException) thrown;
    }

    @Test
    void mapsAllFieldsOfAFullResponse() {
        respondWith(withSuccess(fixture("videos_ok"), MediaType.APPLICATION_JSON));

        VideoMetadata video = provider.getVideo(ID);

        assertThat(video.id()).isEqualTo(ID);
        assertThat(video.title()).isEqualTo("Sample Cooking Video");
        assertThat(video.description()).isEqualTo("A synthetic description about cooking pasta.");
        assertThat(video.tags()).containsExactly("cooking", "pasta", "italian");
        assertThat(video.categoryId()).isEqualTo("26");
        assertThat(video.channelId()).isEqualTo("UCsyntheticchannel0001");
        assertThat(video.channelTitle()).isEqualTo("Sample Kitchen");
        assertThat(video.publishedAt()).isEqualTo(Instant.parse("2024-03-05T10:15:30Z"));
        assertThat(video.duration()).isEqualTo(Duration.ofSeconds(3723));
        assertThat(video.defaultLanguage()).isEqualTo("en");
    }

    @Test
    void requestsOnlyTheNeededPartsAndFields() {
        server.expect(method(HttpMethod.GET))
                .andExpect(requestTo(Matchers.startsWith(YouTubeApiProvider.BASE_URL + "/videos?")))
                .andExpect(queryParam("part", "snippet,contentDetails"))
                .andExpect(queryParam("id", ID))
                .andExpect(queryParam("fields", Matchers.containsString("contentDetails(duration)")))
                .andRespond(withSuccess(fixture("videos_ok"), MediaType.APPLICATION_JSON));

        provider.getVideo(ID);

        server.verify();
    }

    @Test
    void missingTagsAndDescriptionBecomeEmptyNotNull() {
        respondWith(withSuccess(fixture("videos_no_tags"), MediaType.APPLICATION_JSON));

        VideoMetadata video = provider.getVideo(ID);

        assertThat(video.tags()).isNotNull().isEmpty();
        assertThat(video.description()).isNotNull().isEmpty();
        assertThat(video.defaultLanguage()).isNull();
        assertThat(video.duration()).isEqualTo(Duration.ofSeconds(45));
    }

    @Test
    void unparsableValuesAreUnknownNeverZero() {
        respondWith(withSuccess(fixture("videos_bad_values"), MediaType.APPLICATION_JSON));

        VideoMetadata video = provider.getVideo(ID);

        assertThat(video.duration()).isNull();
        assertThat(video.publishedAt()).isNull();
        assertThat(video.tags()).containsExactly("ok");
    }

    @Test
    void emptyItemsMeansUnavailable() {
        respondWith(withSuccess(fixture("videos_empty"), MediaType.APPLICATION_JSON));

        YouTubeApiException e = thrownBy();

        assertThat(e).isInstanceOf(VideoUnavailableException.class);
        assertThat(e.errorCode()).isEqualTo(ErrorCode.VIDEO_UNAVAILABLE);
        assertThat(e).hasMessageContaining("private, deleted or unavailable");
    }

    @ParameterizedTest
    @CsvSource({
            "FORBIDDEN, quota_exceeded, QUOTA_EXCEEDED",
            "FORBIDDEN, rate_limited, RATE_LIMITED",
            "FORBIDDEN, forbidden, ACCESS_DENIED",
            "BAD_REQUEST, key_invalid, API_KEY_INVALID",
            "BAD_REQUEST, bad_request, BAD_REQUEST",
            "UNAUTHORIZED, forbidden, AUTHENTICATION_FAILED",
            "NOT_FOUND, bad_request, VIDEO_UNAVAILABLE",
            "TOO_MANY_REQUESTS, bad_request, RATE_LIMITED",
            "INTERNAL_SERVER_ERROR, bad_request, UPSTREAM_UNAVAILABLE",
            "BAD_GATEWAY, bad_request, UPSTREAM_UNAVAILABLE",
            "SERVICE_UNAVAILABLE, bad_request, UPSTREAM_UNAVAILABLE",
            "I_AM_A_TEAPOT, bad_request, API_ERROR"
    })
    void httpFailuresMapToErrorCodes(HttpStatus status, String fixtureName, ErrorCode expected) {
        respondWith(json(status, fixtureName));

        assertThat(thrownBy().errorCode()).isEqualTo(expected);
    }

    @Test
    void nonJsonErrorBodyFallsBackToStatus() {
        respondWith(withStatus(HttpStatus.BAD_GATEWAY).body("<html>Bad gateway</html>"));

        assertThat(thrownBy().errorCode()).isEqualTo(ErrorCode.UPSTREAM_UNAVAILABLE);
    }

    @Test
    void networkFailureAndTimeoutBecomeNetworkError() {
        respondWith(withException(new SocketTimeoutException("read timed out")));

        assertThat(thrownBy().errorCode()).isEqualTo(ErrorCode.NETWORK_ERROR);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            {}                                  |
            {"items": "nope"}                   |
            {"items": [42]}                     |
            not json at all                     |
            """)
    void malformedResponsesBecomeInvalidResponse(String body) {
        respondWith(withSuccess(body, MediaType.APPLICATION_JSON));

        assertThat(thrownBy().errorCode()).isEqualTo(ErrorCode.INVALID_RESPONSE);
    }

    @Test
    void itemWithoutSnippetIsInvalidResponse() {
        respondWith(withSuccess(fixture("videos_no_snippet"), MediaType.APPLICATION_JSON));

        assertThat(thrownBy().errorCode()).isEqualTo(ErrorCode.INVALID_RESPONSE);
    }

    @Test
    void errorMessagesNeverEchoTheResponseBody() {
        respondWith(withStatus(HttpStatus.FORBIDDEN).contentType(MediaType.APPLICATION_JSON)
                .body("{\"error\":{\"errors\":[{\"reason\":\"quotaExceeded\"}],\"message\":\"SECRET-DETAIL\"}}"));

        assertThatThrownBy(() -> provider.getVideo(ID))
                .hasMessage(ErrorCode.QUOTA_EXCEEDED.message())
                .hasMessageNotContaining("SECRET-DETAIL");
    }
}
