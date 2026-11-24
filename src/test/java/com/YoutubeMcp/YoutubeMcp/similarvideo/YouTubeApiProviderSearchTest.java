package com.YoutubeMcp.YoutubeMcp.similarvideo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/** Search and batch-fetch calls, tested with fixtures only: no network, no quota (TQ-5). */
class YouTubeApiProviderSearchTest {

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
            return new ClassPathResource("fixtures/" + name + ".json").getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Test
    void searchReturnsVideoIdsAndSkipsResultsWithoutOne() {
        server.expect(requestTo(Matchers.startsWith(YouTubeApiProvider.BASE_URL + "/search?")))
                .andRespond(withSuccess(fixture("search_ok"), MediaType.APPLICATION_JSON));

        List<String> ids = provider.searchVideoIds("pasta", 10);

        assertThat(ids).containsExactly("aaaaaaaaaaa", "bbbbbbbbbbb", "ccccccccccc");
    }

    @Test
    void searchAsksForVideosOnlyWithTheRequestedLimitAndMinimalFields() {
        server.expect(requestTo(Matchers.startsWith(YouTubeApiProvider.BASE_URL + "/search?")))
                .andExpect(queryParam("part", "id"))
                .andExpect(queryParam("type", "video"))
                .andExpect(queryParam("maxResults", "7"))
                .andExpect(queryParam("q", "pasta"))
                .andExpect(queryParam("fields", Matchers.containsString("videoId")))
                .andRespond(withSuccess("{\"items\":[]}", MediaType.APPLICATION_JSON));

        provider.searchVideoIds("pasta", 7);

        server.verify();
    }

    @Test
    void searchTextFromVideoMetadataCannotAddOrChangeQueryParameters() {
        // Tags and titles are untrusted. The & + # and = must be encoded, not sent as they are.
        server.expect(requestTo(Matchers.startsWith(YouTubeApiProvider.BASE_URL + "/search?")))
                .andExpect(queryParam("q", "r%26b%20%2Bsoul%20%231%20key%3Devil"))
                .andExpect(queryParam("type", "video"))
                .andRespond(withSuccess("{\"items\":[]}", MediaType.APPLICATION_JSON));

        provider.searchVideoIds("r&b +soul #1 key=evil", 10);

        server.verify();
    }

    @Test
    void searchTextCannotSmuggleInAnExtraParameter() {
        server.expect(requestTo(Matchers.not(Matchers.containsString("&maxResults=999"))))
                .andRespond(withSuccess("{\"items\":[]}", MediaType.APPLICATION_JSON));

        provider.searchVideoIds("pasta&maxResults=999", 10);

        server.verify();
    }

    @Test
    void searchWithNoResultsIsAnEmptyListNotAnError() {
        server.expect(requestTo(Matchers.startsWith(YouTubeApiProvider.BASE_URL + "/search?")))
                .andRespond(withSuccess("{\"items\":[]}", MediaType.APPLICATION_JSON));

        assertThat(provider.searchVideoIds("nothing matches", 10)).isEmpty();
    }

    @Test
    void searchFailuresUseTheSameErrorMapping() {
        server.expect(requestTo(Matchers.startsWith(YouTubeApiProvider.BASE_URL + "/search?")))
                .andRespond(withStatus(HttpStatus.FORBIDDEN).contentType(MediaType.APPLICATION_JSON)
                        .body(fixture("quota_exceeded")));

        Throwable thrown = catchThrowable(() -> provider.searchVideoIds("pasta", 10));

        assertThat(thrown).isInstanceOfSatisfying(YouTubeApiException.class,
                e -> assertThat(e.errorCode()).isEqualTo(ErrorCode.QUOTA_EXCEEDED));
    }

    @Test
    void searchWithAMalformedBodyIsAnInvalidResponse() {
        server.expect(requestTo(Matchers.startsWith(YouTubeApiProvider.BASE_URL + "/search?")))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        Throwable thrown = catchThrowable(() -> provider.searchVideoIds("pasta", 10));

        assertThat(thrown).isInstanceOfSatisfying(YouTubeApiException.class,
                e -> assertThat(e.errorCode()).isEqualTo(ErrorCode.INVALID_RESPONSE));
    }

    @Test
    void batchFetchSendsAllIdsInOneCall() {
        server.expect(requestTo(Matchers.startsWith(YouTubeApiProvider.BASE_URL + "/videos?")))
                .andExpect(queryParam("id", "aaaaaaaaaaa%2Cbbbbbbbbbbb%2Cccccccccccc"))
                .andExpect(queryParam("part", "snippet,contentDetails"))
                .andRespond(withSuccess(fixture("videos_batch"), MediaType.APPLICATION_JSON));

        provider.getVideos(List.of("aaaaaaaaaaa", "bbbbbbbbbbb", "ccccccccccc"));

        server.verify();
    }

    @Test
    void batchFetchMapsEachVideoAndSkipsItemsWithoutMetadata() {
        server.expect(requestTo(Matchers.startsWith(YouTubeApiProvider.BASE_URL + "/videos?")))
                .andRespond(withSuccess(fixture("videos_batch"), MediaType.APPLICATION_JSON));

        List<VideoMetadata> videos = provider.getVideos(List.of("aaaaaaaaaaa", "ccccccccccc", "ddddddddddd"));

        assertThat(videos).extracting(VideoMetadata::id).containsExactly("aaaaaaaaaaa", "ccccccccccc");
        assertThat(videos.get(0).title()).isEqualTo("First Synthetic Video");
        assertThat(videos.get(0).tags()).containsExactly("alpha", "beta");
        assertThat(videos.get(0).duration()).isEqualTo(Duration.ofMinutes(5));
        assertThat(videos.get(1).tags()).isEmpty();
        assertThat(videos.get(1).duration()).isEqualTo(Duration.ofSeconds(630));
    }

    @Test
    void batchFetchWhereEveryVideoIsGoneIsAnEmptyListNotAnError() {
        server.expect(requestTo(Matchers.startsWith(YouTubeApiProvider.BASE_URL + "/videos?")))
                .andRespond(withSuccess(fixture("videos_empty"), MediaType.APPLICATION_JSON));

        assertThat(provider.getVideos(List.of("aaaaaaaaaaa"))).isEmpty();
    }

    @Test
    void batchFetchFailuresUseTheSameErrorMapping() {
        server.expect(requestTo(Matchers.startsWith(YouTubeApiProvider.BASE_URL + "/videos?")))
                .andRespond(withStatus(HttpStatus.BAD_GATEWAY).body("<html>"));

        Throwable thrown = catchThrowable(() -> provider.getVideos(List.of("aaaaaaaaaaa")));

        assertThat(thrown).isInstanceOfSatisfying(YouTubeApiException.class,
                e -> assertThat(e.errorCode()).isEqualTo(ErrorCode.UPSTREAM_UNAVAILABLE));
    }
}
