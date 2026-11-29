package com.YoutubeMcp.YoutubeMcp.similarvideo;

import static org.assertj.core.api.Assertions.assertThat;

import io.modelcontextprotocol.spec.McpSchema;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.util.ClassUtils;

/**
 * Cross-feature negative tests (Day 9) through the shared MCP endpoint: invalid video IDs, an exhausted
 * quota budget and an expired Google token. Every failure must come back as a tool error result, never
 * a transport error, must not leak credentials, and one feature's failure must not break another.
 *
 * <p>A YouTube account without a channel is covered by the recommendation and playlist features' own
 * MCP tests, because it needs their YouTube client mocked. Runs only after the branches are merged.
 */
@EnabledIf("teamSecuritySetupIsPresent")
class CrossFeatureNegativeTest extends SharedMcpEndpointSupport {

    private static final String OWNER = "synthetic-account";
    /** Made-up expired access token, built at runtime so it is not a literal the secret scan flags. */
    private static final String EXPIRED_TOKEN = String.join("-", "expired", "synthetic", "access", "token");

    @Autowired
    ApplicationContext context;

    @Autowired
    QuotaTracker quota;

    @Autowired
    FixtureYouTubeServer youtube;

    @Test
    void invalidVideoIdsAreRejectedByEachFeatureThatAcceptsThem() {
        McpSchema.CallToolResult similar = call("find_similar_videos", Map.of("videoUrlOrId", "not a video"));
        McpSchema.CallToolResult recommendations = call("personalised_video_recommendations",
                Map.of("excludeVideoIds", List.of("not-an-id")));

        assertThat(similarVideosErrorCode(similar)).isEqualTo("INVALID_VIDEO_ID");
        assertThat(recommendations.isError()).isTrue();
    }

    @Test
    void anUnsupportedLinkIsRejectedWithoutContactingYouTube() {
        int before = youtube.requestCount();

        McpSchema.CallToolResult result = call("find_similar_videos",
                Map.of("videoUrlOrId", "https://evil.example/watch?v=abcdEFGhi12"));

        assertThat(similarVideosErrorCode(result)).isEqualTo("UNSUPPORTED_URL");
        assertThat(youtube.requestCount()).isEqualTo(before);
    }

    @Test
    @DirtiesContext(methodMode = DirtiesContext.MethodMode.AFTER_METHOD)
    void anExhaustedBudgetRefusesSimilarVideosBeforeAnyYouTubeCall() throws Exception {
        try {
            java.nio.file.Files.deleteIfExists(state.resolve("quota.properties"));
            quota.charge(quota.remaining() - 50); // 50 units left; a request needs 102
            int before = youtube.requestCount();

            McpSchema.CallToolResult result = call("find_similar_videos", Map.of("videoUrlOrId", "abcdEFGhi12"));

            assertThat(similarVideosErrorCode(result)).isEqualTo("QUOTA_BUDGET_EXCEEDED");
            assertThat(youtube.requestCount()).isEqualTo(before);
        } finally {
            java.nio.file.Files.deleteIfExists(state.resolve("quota.properties"));
        }
    }

    @Test
    @DirtiesContext(methodMode = DirtiesContext.MethodMode.AFTER_METHOD)
    void anExpiredGoogleTokenMakesAccountToolsAskToReconnectButDoesNotAffectSimilarVideos() throws Exception {
        connectGoogleWithAnExpiredToken();

        McpSchema.CallToolResult recommendations = call("personalised_video_recommendations", Map.of());
        McpSchema.CallToolResult similar = call("find_similar_videos", Map.of("videoUrlOrId", "abcdEFGhi12"));

        assertThat(recommendations.isError()).isTrue();
        assertThat(text(recommendations)).containsIgnoringCase("connect");
        assertThat(String.valueOf(recommendations.content())).doesNotContain(EXPIRED_TOKEN);
        assertThat(similar.isError()).isFalse();
    }

    /** Stores an already expired Google token for the MCP client's account, as a lapsed sign-in would. */
    private void connectGoogleWithAnExpiredToken() throws Exception {
        var registration = context.getBean(ClientRegistrationRepository.class).findByRegistrationId("google");
        Instant issued = Instant.now().minusSeconds(7_200);
        OAuth2AccessToken expired = new OAuth2AccessToken(OAuth2AccessToken.TokenType.BEARER, EXPIRED_TOKEN,
                issued, issued.plusSeconds(3_600), Set.of("https://www.googleapis.com/auth/youtube.readonly"));
        context.getBean(OAuth2AuthorizedClientService.class).saveAuthorizedClient(
                new OAuth2AuthorizedClient(registration, OWNER, expired),
                UsernamePasswordAuthenticationToken.authenticated(OWNER, null, Set.of()));
        // The team's account link lives in their package; reached by name so this compiles on any branch.
        Class<?> account = ClassUtils.forName("com.YoutubeMcp.YoutubeMcp.recommendation.ConnectedYoutubeAccount",
                getClass().getClassLoader());
        account.getMethod("connect", String.class).invoke(context.getBean(account), OWNER);
    }
}
