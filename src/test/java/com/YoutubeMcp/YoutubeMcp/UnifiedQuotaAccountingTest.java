package com.YoutubeMcp.YoutubeMcp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.YoutubeMcp.YoutubeMcp.playlist.PlaylistProposals;
import com.YoutubeMcp.YoutubeMcp.playlist.PlaylistWorkflow;
import com.YoutubeMcp.YoutubeMcp.recommendation.DailyQuotaBudget;
import com.YoutubeMcp.YoutubeMcp.recommendation.GoogleYoutubeTokenSource;
import com.YoutubeMcp.YoutubeMcp.recommendation.RecommendationException;
import com.YoutubeMcp.YoutubeMcp.recommendation.RecommendationRequest;
import com.YoutubeMcp.YoutubeMcp.recommendation.YoutubeAccountReader;
import com.YoutubeMcp.YoutubeMcp.recommendation.YoutubeApi;
import com.YoutubeMcp.YoutubeMcp.similarchannel.ChannelErrorCode;
import com.YoutubeMcp.YoutubeMcp.similarchannel.ChannelProvider;
import com.YoutubeMcp.YoutubeMcp.similarchannel.ChannelServiceResult;
import com.YoutubeMcp.YoutubeMcp.similarchannel.QuotaTrackingChannelProvider;
import com.YoutubeMcp.YoutubeMcp.similarchannel.RetryingChannelProvider;
import com.YoutubeMcp.YoutubeMcp.similarchannel.SimilarChannelService;
import com.YoutubeMcp.YoutubeMcp.similarchannel.YouTubeChannelApiProvider;
import com.YoutubeMcp.YoutubeMcp.similarvideo.CacheProperties;
import com.YoutubeMcp.YoutubeMcp.similarvideo.CachingYouTubeProvider;
import com.YoutubeMcp.YoutubeMcp.similarvideo.CandidateService;
import com.YoutubeMcp.YoutubeMcp.similarvideo.ErrorCode;
import com.YoutubeMcp.YoutubeMcp.similarvideo.QuotaTracker;
import com.YoutubeMcp.YoutubeMcp.similarvideo.QuotaTrackingProvider;
import com.YoutubeMcp.YoutubeMcp.similarvideo.RetryingYouTubeProvider;
import com.YoutubeMcp.YoutubeMcp.similarvideo.ScoringWeights;
import com.YoutubeMcp.YoutubeMcp.similarvideo.ServiceResult;
import com.YoutubeMcp.YoutubeMcp.similarvideo.SimilarVideoService;
import com.YoutubeMcp.YoutubeMcp.similarvideo.SimilarityProperties;
import com.YoutubeMcp.YoutubeMcp.similarvideo.SimilarityScorer;
import com.YoutubeMcp.YoutubeMcp.similarvideo.YouTubeApiProvider;
import com.YoutubeMcp.YoutubeMcp.similarvideo.YouTubeProvider;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;

/**
 * Verifies unified quota accounting across discovery (similar videos + similar channels) and
 * OAuth-backed features (recommendations, engagement, playlists) sharing one {@link DailyQuotaBudget}
 * (SRS NFR-03, assignment TQ-6).
 */
class UnifiedQuotaAccountingTest {

    @TempDir
    Path tempDir;

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Test
    void spendingQuotaInDiscoveryReducesOAuthBalanceAndRejectsOverBudgetBeforeCall() {
        var clock = Clock.systemUTC();
        var stateFile = tempDir.resolve("quota.properties");
        var sharedBudget = new DailyQuotaBudget(200, stateFile, clock);
        var tracker = new QuotaTracker(sharedBudget);

        // Set up similar-channel discovery sharing the same QuotaTracker -> DailyQuotaBudget
        RestClient.Builder channelBuilder = RestClient.builder().baseUrl(YouTubeChannelApiProvider.BASE_URL);
        MockRestServiceServer channelServer = MockRestServiceServer.bindTo(channelBuilder).build();
        channelServer.expect(request -> assertThat(request.getURI().getPath()).endsWith("/channels"))
                .andRespond(org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess(
                        """
                        {"items":[{"id":"UCseedChannel00000000001","snippet":{"title":"ML Channel"}}]}
                        """, MediaType.APPLICATION_JSON));
        channelServer.expect(request -> assertThat(request.getURI().getPath()).endsWith("/search"))
                .andRespond(org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess(
                        """
                        {"items":[{"id":{"channelId":"UCcandidate0000000000001"}}]}
                        """, MediaType.APPLICATION_JSON));
        channelServer.expect(request -> assertThat(request.getURI().getPath()).endsWith("/channels"))
                .andRespond(org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess(
                        """
                        {"items":[{"id":"UCcandidate0000000000001","snippet":{"title":"AI Channel"}}]}
                        """, MediaType.APPLICATION_JSON));

        ChannelProvider channelProvider = new QuotaTrackingChannelProvider(
                new YouTubeChannelApiProvider(channelBuilder.build()), tracker);
        var channelService = new SimilarChannelService(channelProvider, tracker);
        try {
            var res = channelService.tryFindSimilar("UCseedChannel00000000001", 5);
            assertThat(res).isInstanceOf(ChannelServiceResult.Success.class);
        } finally {
            channelService.destroy();
        }
        channelServer.verify();

        // 102 units spent -> 98 left in the shared budget
        assertThat(sharedBudget.usedToday()).isEqualTo(102);
        assertThat(sharedBudget.remaining()).isEqualTo(98);
        assertThat(tracker.remaining()).isEqualTo(98);

        // Now OAuth recommendation workflow wants 210 units (9 source + 201 candidate) -> rejected before any call
        YoutubeApi api = mock(YoutubeApi.class);
        GoogleYoutubeTokenSource tokens = mock(GoogleYoutubeTokenSource.class);
        when(tokens.accessToken()).thenReturn("synthetic-token");
        var accountReader = new YoutubeAccountReader(api, tokens, sharedBudget);

        assertThatThrownBy(() -> accountReader.recommend(RecommendationRequest.defaults(), "Java"))
                .isInstanceOf(RecommendationException.class)
                .satisfies(e -> assertThat(((RecommendationException) e).code())
                        .isEqualTo(RecommendationException.Code.QUOTA_EXCEEDED));
        verifyNoInteractions(api);
    }

    @Test
    void spendingQuotaInOAuthReducesDiscoveryBalanceAndRejectsOverBudgetBeforeCall() {
        var clock = Clock.systemUTC();
        var stateFile = tempDir.resolve("quota.properties");
        // Budget 215: recommendations uses 9 + 100 + 1 = 110 (actual calls, releasing unused 100 from search page 2)
        //Wait: use 200 budget? Let's use 215 so recommend(210 upfront) passes, commits 104, leaves 111.
        // Wait: 111 is enough for 102! Let's use 211 -> commits 104, leaves 107; or run readAll + search to leave < 102!
        var sharedBudget = new DailyQuotaBudget(210, stateFile, clock);
        var tracker = new QuotaTracker(sharedBudget);

        YoutubeApi api = mock(YoutubeApi.class);
        GoogleYoutubeTokenSource tokens = mock(GoogleYoutubeTokenSource.class);
        when(tokens.accessToken()).thenReturn("synthetic-token");
        when(tokens.principalName()).thenReturn("user-1");
        when(tokens.accessFor("user-1", false)).thenReturn("synthetic-token");

        when(api.get(eq("videos"), anyMap(), anyString()))
                .thenReturn(MAPPER.readTree("""
                        {"items":[{"id":"AAAAAAAAAAA","snippet":{"title":"Java basics","tags":["java"],"categoryId":"27"},"contentDetails":{"duration":"PT5M"}}]}
                        """));
        when(api.get(eq("subscriptions"), anyMap(), anyString())).thenReturn(MAPPER.readTree("{\"items\":[]}"));
        when(api.get(eq("playlists"), anyMap(), anyString())).thenReturn(MAPPER.readTree("{\"items\":[]}"));
        when(api.get(eq("search"), anyMap(), anyString())).thenReturn(MAPPER.readTree("""
                {"items":[{"id":{"videoId":"BBBBBBBBBBB"}}],"nextPageToken":"page2"}
                """));

        var accountReader = new YoutubeAccountReader(api, tokens, sharedBudget);
        // 3 source calls (3) + 2 search pages (200) + 1 videos batch (1) = 204 units committed -> 6 units left!
        accountReader.recommend(RecommendationRequest.defaults(), "Java");
        assertThat(sharedBudget.usedToday()).isEqualTo(204);
        assertThat(tracker.remaining()).isEqualTo(6);

        // Now similar-video discovery (needs 102) AND similar-channel discovery (needs 102) MUST be rejected before any API call
        YouTubeProvider untouchedVideos = mock(YouTubeProvider.class);
        var videoService = new SimilarVideoService(
                untouchedVideos, new CandidateService(untouchedVideos, tracker),
                new SimilarityScorer(ScoringWeights.DEFAULT), tracker,
                new SimilarityProperties(null, null, null, null, null, null));

        ChannelProvider untouchedChannels = mock(ChannelProvider.class);
        var channelService = new SimilarChannelService(untouchedChannels, tracker);
        try {
            var vRes = videoService.tryFindSimilar("abcdEFGhi12", 5);
            assertThat(vRes).isInstanceOf(ServiceResult.Failure.class);
            assertThat(((ServiceResult.Failure<?>) vRes).code()).isEqualTo(ErrorCode.QUOTA_BUDGET_EXCEEDED);

            var cRes = channelService.tryFindSimilar("UCseedChannel00000000001", 5);
            assertThat(cRes).isInstanceOf(ChannelServiceResult.Failure.class);
            assertThat(((ChannelServiceResult.Failure<?>) cRes).code()).isEqualTo(ChannelErrorCode.QUOTA_BUDGET_EXCEEDED);
        } finally {
            videoService.destroy();
            channelService.destroy();
        }
        verifyNoInteractions(untouchedVideos, untouchedChannels);

        // Even a playlist preview (needs 202 for search, or 2 with candidateIds -> 2 <= 6, wait: 6 >= 2!)
        var proposals = new PlaylistProposals(clock, Duration.ofMinutes(10));
        var workflow = new PlaylistWorkflow(api, tokens, sharedBudget, accountReader, proposals);
        assertThatThrownBy(() -> workflow.preview("Study", "Java", 600, 300, null, List.of(), null))
                .isInstanceOf(RecommendationException.class)
                .satisfies(e -> assertThat(((RecommendationException) e).code())
                        .isEqualTo(RecommendationException.Code.QUOTA_EXCEEDED));
    }

    @Test
    void workflowReservationPreventsDoubleCountingAndReleasesUnusedHoldOnCacheHit() {
        var clock = Clock.systemUTC();
        var stateFile = tempDir.resolve("quota.properties");
        var sharedBudget = new DailyQuotaBudget(1_000, stateFile, clock);
        var tracker = new QuotaTracker(sharedBudget);

        RestClient.Builder builder = RestClient.builder().baseUrl(YouTubeChannelApiProvider.BASE_URL);
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(request -> assertThat(request.getURI().getPath()).endsWith("/videos"))
                .andRespond(org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess(
                        """
                        {"items":[{"id":"abcdEFGhi12","snippet":{"title":"Java Streams","tags":["java"],"categoryId":"27"},"contentDetails":{"duration":"PT5M"}}]}
                        """, MediaType.APPLICATION_JSON));
        server.expect(request -> assertThat(request.getURI().getPath()).endsWith("/search"))
                .andRespond(org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess(
                        """
                        {"items":[{"id":{"videoId":"BBBBBBBBBBB"}}]}
                        """, MediaType.APPLICATION_JSON));
        server.expect(request -> assertThat(request.getURI().getPath()).endsWith("/videos"))
                .andRespond(org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess(
                        """
                        {"items":[{"id":"BBBBBBBBBBB","snippet":{"title":"Java Streams Advanced","tags":["java"],"categoryId":"27"},"contentDetails":{"duration":"PT6M"}}]}
                        """, MediaType.APPLICATION_JSON));

        YouTubeProvider provider = new CachingYouTubeProvider(
                new RetryingYouTubeProvider(
                        new QuotaTrackingProvider(new YouTubeApiProvider(builder.build()), tracker)),
                new CacheProperties(Duration.ofHours(6), Duration.ofMinutes(30)));
        var videoService = new SimilarVideoService(
                provider, new CandidateService(provider, tracker),
                new SimilarityScorer(ScoringWeights.DEFAULT), tracker,
                new SimilarityProperties(null, null, null, null, null, null));

        try {
            // First call: reserves 102 upfront, commits exactly 102 (no double-counting!), activeReservations returns to 0
            assertThat(videoService.tryFindSimilar("abcdEFGhi12", 5)).isInstanceOf(ServiceResult.Success.class);
            assertThat(sharedBudget.usedToday()).isEqualTo(102);
            assertThat(sharedBudget.activeReservations()).isZero();
            assertThat(sharedBudget.remaining()).isEqualTo(898);

            // Second call: cache hit -> reserves 102 upfront, 0 API calls made, releases 102 on close -> 0 extra charge!
            assertThat(videoService.tryFindSimilar("abcdEFGhi12", 5)).isInstanceOf(ServiceResult.Success.class);
            assertThat(sharedBudget.usedToday()).isEqualTo(102);
            assertThat(sharedBudget.activeReservations()).isZero();
            assertThat(sharedBudget.remaining()).isEqualTo(898);
        } finally {
            videoService.destroy();
        }
        server.verify();

        // Reload from state file -> persists the exact 102 units used
        var reloaded = new DailyQuotaBudget(1_000, stateFile, clock);
        assertThat(reloaded.usedToday()).isEqualTo(102);
        assertThat(reloaded.remaining()).isEqualTo(898);
    }
}

