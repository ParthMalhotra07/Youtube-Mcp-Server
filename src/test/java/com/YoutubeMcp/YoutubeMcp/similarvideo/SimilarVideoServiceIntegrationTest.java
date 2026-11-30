package com.YoutubeMcp.YoutubeMcp.similarvideo;

import static org.assertj.core.api.Assertions.assertThat;

import io.modelcontextprotocol.spec.McpSchema;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The real service, candidate search, scorer, ranker and tool, wired together over
 * {@link FakeYouTubeProvider} with the fixture videos: no HTTP and no credentials. Checks the whole
 * request from a video ID to the tool's JSON.
 */
class SimilarVideoServiceIntegrationTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String SOURCE_ID = "abcdEFGhi12";
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-06-01T00:00:00Z"), ZoneOffset.UTC);

    private FakeYouTubeProvider youtube;
    private QuotaTracker quota;
    private SimilarVideoService service;

    @BeforeEach
    void setUp() {
        youtube = FakeYouTubeProvider.fromFixtures();
        quota = new QuotaTracker(10_000, Clock.systemUTC());
        service = new SimilarVideoService(youtube, new CandidateService(youtube, quota),
                new SimilarityScorer(ScoringWeights.DEFAULT, CLOCK), quota,
                new SimilarityProperties(null, null, null, null, null, null, null));
    }

    @AfterEach
    void tearDown() {
        service.destroy();
    }

    @Test
    void findsRanksAndDescribesSimilarVideosFromTheFixtures() {
        SimilarVideoResult result = service.findSimilar("https://youtu.be/" + SOURCE_ID, 10);

        assertThat(result.status()).isEqualTo(SimilarVideoResult.STATUS_SUCCESS);
        assertThat(result.source().videoId()).isEqualTo(SOURCE_ID);
        assertThat(result.source().title()).isEqualTo("Sample Cooking Video");
        assertThat(result.items()).isNotEmpty();
        assertThat(result.items()).extracting(SimilarVideoResult.SimilarVideo::videoId)
                .isSubsetOf("aaaaaaaaaaa", "ccccccccccc")
                .doesNotHaveDuplicates()
                .doesNotContain(SOURCE_ID);
        for (int i = 0; i < result.items().size(); i++) {
            var item = result.items().get(i);
            assertThat(item.rank()).isEqualTo(i + 1);
            assertThat(item.similarityScore()).isBetween(0.0, 1.0);
            assertThat(item.url()).isEqualTo("https://www.youtube.com/watch?v=" + item.videoId());
            if (i > 0) {
                assertThat(item.similarityScore()).isLessThanOrEqualTo(result.items().get(i - 1).similarityScore());
            }
        }
    }

    @Test
    void searchesForTheTopTfIdfTermsOfTheSourceTitleAndTags() {
        service.findSimilar(SOURCE_ID, 10);

        assertThat(youtube.searchQueries()).containsExactly("cooking sample pasta italian");
    }

    @Test
    void aSearchHitMissingFromTheBatchIsReportedNotReturned() {
        SimilarVideoResult result = service.findSimilar(SOURCE_ID, 10);

        assertThat(result.items()).extracting(SimilarVideoResult.SimilarVideo::videoId).doesNotContain("bbbbbbbbbbb");
        assertThat(result.notices()).containsExactly("1 candidate video(s) were unavailable and skipped.");
    }

    @Test
    void usesOneVideoCallOneSearchAndOneBatch() {
        service.findSimilar(SOURCE_ID, 10);

        assertThat(youtube.videoCalls()).isEqualTo(1);
        assertThat(youtube.searchQueries()).hasSize(1);
        assertThat(youtube.batchCalls()).isEqualTo(1);
    }

    @Test
    void theSameRequestGivesTheSameResult() {
        assertThat(service.findSimilar(SOURCE_ID, 10)).isEqualTo(service.findSimilar(SOURCE_ID, 10));
    }

    @Test
    void maxResultsLimitsTheList() {
        assertThat(service.findSimilar(SOURCE_ID, 1).items()).hasSize(1);
    }

    @Test
    void anUnknownVideoIsReportedAsUnavailable() {
        var outcome = service.tryFindSimilar("zzzzzzzzzzz", 10);

        assertThat(outcome).isEqualTo(ServiceResult.failure(ErrorCode.VIDEO_UNAVAILABLE));
        assertThat(youtube.searchQueries()).isEmpty();
    }

    @Test
    void aYouTubeOutageIsReportedWithItsCode() {
        youtube.failWith(new YouTubeApiException(ErrorCode.NETWORK_ERROR));

        assertThat(service.tryFindSimilar(SOURCE_ID, 10)).isEqualTo(ServiceResult.failure(ErrorCode.NETWORK_ERROR));
    }

    @Test
    void aVideoWithNoCandidatesGivesAnEmptyListAndANotice() {
        youtube.searchReturns(List.of());

        SimilarVideoResult result = service.findSimilar(SOURCE_ID, 10);

        assertThat(result.items()).isEmpty();
        assertThat(result.notices()).containsExactly("No candidate videos were found for this video.");
    }

    @Test
    void aNewerCopyOfACandidateOutranksAnOlderOne() {
        VideoMetadata source = youtube.getVideo(SOURCE_ID);
        youtube.add(copy(source, "newer000001", Instant.parse("2026-05-01T00:00:00Z")))
                .add(copy(source, "older000001", Instant.parse("2016-05-01T00:00:00Z")))
                .searchReturns(List.of("older000001", "newer000001"));

        SimilarVideoResult result = service.findSimilar(SOURCE_ID, 10);

        assertThat(result.items()).extracting(SimilarVideoResult.SimilarVideo::videoId)
                .containsExactly("newer000001", "older000001");
    }

    @Test
    void theToolReturnsTheResultAsSuccessJson() {
        McpSchema.CallToolResult result = new SimilarVideosTool(service).findSimilarVideos(SOURCE_ID, 5);

        JsonNode body = JSON.readTree(((McpSchema.TextContent) result.content().get(0)).text());
        assertThat(result.isError()).isFalse();
        assertThat(body.get("status").asString()).isEqualTo("success");
        assertThat(body.get("source").get("videoId").asString()).isEqualTo(SOURCE_ID);
        assertThat(body.get("items").isArray()).isTrue();
    }

    private static VideoMetadata copy(VideoMetadata video, String id, Instant publishedAt) {
        return new VideoMetadata(id, video.title(), video.description(), video.tags(), video.categoryId(),
                video.channelId(), video.channelTitle(), publishedAt, Duration.from(video.duration()),
                video.defaultLanguage());
    }
}
