package com.YoutubeMcp.YoutubeMcp.resources;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;

import com.YoutubeMcp.YoutubeMcp.similarchannel.ChannelProvider;
import com.YoutubeMcp.YoutubeMcp.similarvideo.QuotaTracker;
import com.YoutubeMcp.YoutubeMcp.similarvideo.YouTubeProvider;
import io.modelcontextprotocol.server.McpServerFeatures.SyncResourceSpecification;
import io.modelcontextprotocol.spec.McpSchema;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Tests for SRS FR-01 and FR-02 read-only MCP resources in the default (non-OAuth) profile.
 * Verifies discoverability, accurate reflection of active tools/resources, local-estimate quota
 * labels, zero YouTube API calls, and zero leaked secrets.
 */
@SpringBootTest(properties = "youtube.api-key=SYNTHETIC-RESOURCES-TEST-KEY")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class ServerInfoResourcesTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @MockitoBean
    YouTubeProvider videoProvider;

    @MockitoBean
    ChannelProvider channelProvider;

    @Autowired
    QuotaTracker quota;

    @Autowired
    @Qualifier("resourceSpecs")
    List<SyncResourceSpecification> resourceSpecs;

    private SyncResourceSpecification resource(String uri) {
        return resourceSpecs.stream()
                .filter(spec -> spec.resource().uri().equals(uri))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Resource not registered: " + uri));
    }

    private JsonNode read(String uri) {
        McpSchema.ReadResourceResult result = resource(uri).readHandler()
                .apply(null, new McpSchema.ReadResourceRequest(uri));
        assertThat(result.contents()).hasSize(1);
        McpSchema.TextResourceContents contents = (McpSchema.TextResourceContents) result.contents().get(0);
        assertThat(contents.mimeType()).isEqualTo("application/json");
        assertThat(contents.text()).doesNotContain("SYNTHETIC-RESOURCES-TEST-KEY", "ya29.", "Bearer ");
        return JSON.readTree(contents.text());
    }

    @Test
    void capabilitiesAndQuotaResourcesAreDiscoverable() {
        assertThat(resourceSpecs)
                .extracting(spec -> spec.resource().uri())
                .contains("youtube://capabilities", "youtube://quota");
    }

    @Test
    void capabilitiesReflectsRunningNonOAuthConfigurationAndMakesZeroApiCalls() {
        JsonNode body = read("youtube://capabilities");

        assertThat(body.get("oauthFeaturesEnabled").asBoolean()).isFalse();
        assertThat(body.get("makesYouTubeApiCalls").asBoolean()).isFalse();

        List<String> toolNames = new java.util.ArrayList<>();
        body.get("tools").forEach(t -> toolNames.add(t.get("name").asString()));
        assertThat(toolNames).containsExactlyInAnyOrder("find_similar_videos", "find_similar_channels");
        assertThat(toolNames).doesNotContain(
                "personalised_video_recommendations",
                "analyze_youtube_engagement",
                "propose_youtube_playlist",
                "create_confirmed_youtube_playlist");

        List<String> resourceUris = new java.util.ArrayList<>();
        body.get("resources").forEach(r -> {
            if (r.has("uri")) resourceUris.add(r.get("uri").asString());
            if (r.has("uriTemplate")) resourceUris.add(r.get("uriTemplate").asString());
        });
        assertThat(resourceUris).containsExactlyInAnyOrder("youtube://capabilities", "youtube://quota");

        verifyNoInteractions(videoProvider, channelProvider);
    }

    @Test
    void quotaResourceLabelsLocalEstimatesTracksChangesAndMakesZeroApiCalls() {
        quota.charge(102);

        JsonNode body = read("youtube://quota");

        assertThat(body.get("isLocalEstimate").asBoolean()).isTrue();
        assertThat(body.get("makesYouTubeApiCalls").asBoolean()).isFalse();
        assertThat(body.get("estimateNotice").asString()).containsIgnoringCase("local estimate");
        assertThat(body.get("dailyBudget").asInt()).isEqualTo(10_000);
        assertThat(body.get("estimatedUsedToday").asInt()).isEqualTo(102);
        assertThat(body.get("activeReservations").asInt()).isZero();
        assertThat(body.get("remainingEstimate").asInt()).isEqualTo(10_000 - 102);

        verifyNoInteractions(videoProvider, channelProvider);
    }
}

