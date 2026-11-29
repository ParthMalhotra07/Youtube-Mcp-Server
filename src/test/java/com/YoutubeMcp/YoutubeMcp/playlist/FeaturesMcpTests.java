package com.YoutubeMcp.YoutubeMcp.playlist;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oauth2Login;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.YoutubeMcp.YoutubeMcp.recommendation.ConnectedYoutubeAccount;
import com.YoutubeMcp.YoutubeMcp.recommendation.GoogleYoutubeTokenSource;
import com.YoutubeMcp.YoutubeMcp.recommendation.RecommendationException;
import com.YoutubeMcp.YoutubeMcp.recommendation.RecommendationException.Code;
import com.YoutubeMcp.YoutubeMcp.recommendation.YoutubeApi;
import com.YoutubeMcp.YoutubeMcp.similarvideo.FixtureYouTubeConfiguration;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.json.jackson3.JacksonMcpJsonMapper;
import io.modelcontextprotocol.spec.McpSchema;
import java.net.URI;
import java.net.http.HttpRequest;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "youtube.api-key=synthetic-feature-test-key",
        "spring.security.oauth2.client.registration.google.client-id=synthetic-client",
        "spring.security.oauth2.client.registration.google.client-secret=synthetic-secret",
        "YOUTUBE_MCP_TOKEN=synthetic-mcp-bearer"
})
@AutoConfigureMockMvc
@Import(FixtureYouTubeConfiguration.class)
@ActiveProfiles("youtube")
class FeaturesMcpTests {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final String OWNER = "sample-account";
    private static final String FIRST = "AAAAAAAAAAA";
    private static final String SECOND = "BBBBBBBBBBB";
    private static final String SESSION_TOKEN = "synthetic-youtube-token";
    private static final String PLAYLIST_URL = "https://www.youtube.com/playlist?list=PL_example";
    private static final String INPUT_TITLE = "<script>alert(1)</script>";

    @TempDir static Path state;
    @LocalServerPort int port;
    @Autowired MockMvc mvc;
    @Autowired ClientRegistrationRepository registrations;
    @Autowired OAuth2AuthorizedClientService clients;
    @Autowired ConnectedYoutubeAccount account;
    @MockitoBean YoutubeApi api;

    private McpSyncClient mcp;

    @DynamicPropertySource
    static void storage(DynamicPropertyRegistry properties) {
        properties.add("youtube.quota.state-file", () -> state.resolve("quota.properties").toString());
        properties.add("youtube.playlist.state-file", () -> state.resolve("proposals.json").toString());
        properties.add("youtube.quota.daily-budget", () -> 10000);
    }

    @BeforeEach
    void connect() {
        consent(GoogleYoutubeTokenSource.WRITE_SCOPE);
        var transport = HttpClientStreamableHttpTransport.builder("http://127.0.0.1:" + port)
                .endpoint("/mcp").openConnectionOnStartup(false)
                .jsonMapper(new JacksonMcpJsonMapper(JSON))
                .requestBuilder(HttpRequest.newBuilder().header("Authorization", "Bearer synthetic-mcp-bearer"))
                .build();
        mcp = McpClient.sync(transport).requestTimeout(Duration.ofSeconds(10)).build();
        mcp.initialize();
    }

    @AfterEach
    void closeClient() {
        if (mcp != null) mcp.close();
    }

    @Test
    void engagementUsesBothDateFieldsAndKeepsDuplicatePlaylistEvents() {
        when(api.get(eq("videos"), anyMap(), eq(SESSION_TOKEN))).thenReturn(json("""
                {"items":[{"id":"AAAAAAAAAAA","snippet":{"publishedAt":"2026-11-01T10:00:00Z",
                "channelId":"channel","channelTitle":"Example Channel","categoryId":"27"},"contentDetails":{"duration":"PT4M"}}]}
                """));
        when(api.get(eq("playlists"), anyMap(), eq(SESSION_TOKEN))).thenReturn(json("""
                {"items":[{"id":"likes-playlist"}]}
                """));
        when(api.get(eq("playlistItems"), anyMap(), eq(SESSION_TOKEN))).thenReturn(json("""
                {"items":[{"contentDetails":{"videoId":"AAAAAAAAAAA"},"snippet":{"publishedAt":"2026-11-02T10:00:00Z"}},
                          {"contentDetails":{"videoId":"AAAAAAAAAAA"},"snippet":{"publishedAt":"2026-11-02T12:00:00Z"}}]}
                """));
        when(api.get(eq("subscriptions"), anyMap(), eq(SESSION_TOKEN))).thenThrow(
                new RecommendationException(Code.SOURCE_INACCESSIBLE));

        when(api.get(eq("videoCategories"), anyMap(), eq(SESSION_TOKEN))).thenReturn(json("""
                {"items":[{"id":"27","snippet":{"title":"Education"}}]}
                """));

        var report = result(call("analyze_youtube_engagement", Map.of("earlierStart", "2026-11-01",
                "earlierEnd", "2026-11-01", "laterStart", "2026-11-02", "laterEnd", "2026-11-02")));
        assertThat(report.path("report").path("summary").path("totalVideos").asInt()).isEqualTo(1);
        assertThat(report.path("report").path("publications").path("earlier").path("records").asInt()).isEqualTo(1);
        assertThat(report.path("report").path("playlistAdditions").path("later").path("records").asInt()).isEqualTo(2);
        assertThat(report.path("channelTitles").path("channel").asString()).isEqualTo("Example Channel");
        assertThat(report.path("categoryTitles").path("27").asString()).isEqualTo("Education");
        assertThat(report.path("subscriptionsCoverage").asString()).isEqualTo("INACCESSIBLE");
    }

    @Test
    void approvalRequiresTheBrowserOwnerAndCsrfAndBindsTheExactRevision() throws Exception {
        stubCandidates();
        var old = result(call("propose_youtube_playlist", request("Topic")));
        var oldReference = reference(old);
        var approvalPath = URI.create(old.path("approvalUrl").asString()).getPath();
        assertThat(call("create_confirmed_youtube_playlist", oldReference).isError()).isTrue();
        verify(api, never()).post(anyString(), anyMap(), anyString(), anyMap());
        mvc.perform(get(approvalPath).with(browser("different-account"))).andExpect(status().isNotFound());
        var page = mvc.perform(get(approvalPath).with(browser(OWNER))).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(page).contains("&lt;script&gt;").doesNotContain("<script>");
        mvc.perform(post(approvalPath).with(browser(OWNER)).param("decision", "approve"))
                .andExpect(status().isForbidden());
        approve(old);
        assertThat(mcp.listResourceTemplates().resourceTemplates()).anyMatch(resource ->
                resource.uriTemplate().equals("youtube://playlist-proposals/{proposalId}"));
        var resource = mcp.readResource(new McpSchema.ReadResourceRequest(old.path("resourceUri").asString()));
        assertThat(resource.contents()).hasSize(1);

        var revised = result(call("propose_youtube_playlist", Map.of(
                "title", "Changed", "topic", "Topic", "targetDurationSeconds", 180, "maxVideoDurationSeconds", 120,
                "preferredLanguage", "en", "replacesProposalId", oldReference.get("proposalId"),
                "replacesRevision", oldReference.get("revision"))));
        assertThat(call("create_confirmed_youtube_playlist", oldReference).isError()).isTrue();
        assertThat(call("create_confirmed_youtube_playlist", reference(revised)).isError()).isTrue();
        verify(api, never()).post(anyString(), anyMap(), anyString(), anyMap());
    }

    @Test
    void videoToPlaylistUsesRankedCandidatesAndRequiresBrowserApproval() throws Exception {
        var discovery = result(call("find_similar_videos", Map.of("videoUrlOrId", "abcdEFGhi12")));
        assertThat(discovery.path("status").asString()).isEqualTo("success");
        assertThat(discovery.path("source").path("title").asString()).isNotBlank();
        var candidates = discovery.path("items").values().stream()
                .map(item -> item.path("videoId").asString()).toList();
        assertThat(candidates).contains("aaaaaaaaaaa");

        when(api.get(eq("channels"), anyMap(), eq(SESSION_TOKEN)))
                .thenReturn(json("{\"items\":[{\"id\":\"UC_example\"}]}"));
        when(api.get(eq("videos"), anyMap(), eq(SESSION_TOKEN))).thenReturn(json("""
                {"items":[{"id":"aaaaaaaaaaa","snippet":{"title":"Seed topic practice","defaultAudioLanguage":"en"},
                           "contentDetails":{"duration":"PT2M"}},
                          {"id":"ccccccccccc","snippet":{"title":"Audio language unknown"},
                           "contentDetails":{"duration":"PT1M"}}]}
                """));
        when(api.post(eq("playlists"), anyMap(), eq(SESSION_TOKEN), anyMap()))
                .thenReturn(json("{\"id\":\"PL_example\"}"));
        when(api.post(eq("playlistItems"), anyMap(), eq(SESSION_TOKEN), anyMap()))
                .thenReturn(json("{\"id\":\"item-a\"}"));

        var arguments = new java.util.HashMap<>(request("Seed topic"));
        arguments.put("candidateIds", candidates);
        var proposal = result(call("propose_youtube_playlist", arguments));
        var preview = proposal.path("proposal").path("preview");
        assertThat(preview.path("videos").size()).isEqualTo(1);
        assertThat(preview.path("videos").get(0).path("videoId").asString()).isEqualTo("aaaaaaaaaaa");
        assertThat(preview.path("totalDurationSeconds").asInt()).isEqualTo(120);
        assertThat(preview.path("shortfallSeconds").asInt()).isEqualTo(60);
        verify(api, never()).get(eq("search"), anyMap(), anyString());
        assertThat(call("create_confirmed_youtube_playlist", reference(proposal)).isError()).isTrue();
        verify(api, never()).post(anyString(), anyMap(), anyString(), anyMap());

        approve(proposal);
        var created = result(call("create_confirmed_youtube_playlist", reference(proposal)));
        assertThat(created.path("status").asString()).isEqualTo("COMPLETE");
        assertThat(created.path("playlistUrl").asString()).isEqualTo(PLAYLIST_URL);
        verify(api, times(1)).post(eq("playlistItems"), anyMap(), eq(SESSION_TOKEN), anyMap());
    }

    @Test
    void partialWriteReconcilesAndResumesOnlyMissingVideos() throws Exception {
        stubCandidates();
        var proposal = result(call("propose_youtube_playlist", request("Topic")));
        approve(proposal);
        when(api.post(eq("playlists"), anyMap(), eq(SESSION_TOKEN), anyMap()))
                .thenReturn(json("{\"id\":\"PL_example\"}"));
        when(api.post(eq("playlistItems"), anyMap(), eq(SESSION_TOKEN), anyMap()))
                .thenReturn(json("{\"id\":\"item-a\"}"))
                .thenThrow(new RecommendationException(Code.RATE_LIMITED))
                .thenReturn(json("{\"id\":\"item-b\"}"));

        var partial = result(call("create_confirmed_youtube_playlist", reference(proposal)));
        assertThat(partial.path("status").asString()).isEqualTo("PARTIAL");
        assertThat(partial.path("playlistUrl").asString()).isEqualTo(PLAYLIST_URL);
        assertThat(partial.path("videos").get(0).path("status").asString()).isEqualTo("ADDED");
        assertThat(partial.path("videos").get(1).path("status").asString()).isEqualTo("FAILED");
        when(api.get(eq("playlistItems"), anyMap(), eq(SESSION_TOKEN))).thenReturn(json("""
                {"items":[{"snippet":{"position":0,"resourceId":{"videoId":"AAAAAAAAAAA"}}}]}
                """));

        assertThat(result(call("create_confirmed_youtube_playlist", reference(proposal)))
                .path("status").asString()).isEqualTo("COMPLETE");
        assertThat(result(call("create_confirmed_youtube_playlist", reference(proposal)))
                .path("playlistUrl").asString()).isEqualTo(PLAYLIST_URL);
        verify(api, times(1)).post(eq("playlists"), anyMap(), eq(SESSION_TOKEN), anyMap());
        verify(api, times(3)).post(eq("playlistItems"), anyMap(), eq(SESSION_TOKEN), anyMap());
    }

    @Test
    void ambiguousCreateReconcilesByMarkerWithoutCreatingAnotherPlaylist() throws Exception {
        stubCandidates();
        var proposal = result(call("propose_youtube_playlist", request("Topic")));
        approve(proposal);
        when(api.post(eq("playlists"), anyMap(), eq(SESSION_TOKEN), anyMap()))
                .thenThrow(new RecommendationException(Code.NETWORK_ERROR));
        var ref = reference(proposal);
        String marker = "Created by YouTube MCP. Proposal " + ref.get("proposalId");
        JsonNode located = JSON.valueToTree(Map.of("items", java.util.List.of(
                Map.of("id", "PL_example", "snippet", Map.of("description", marker)))));
        when(api.get(eq("playlists"), anyMap(), eq(SESSION_TOKEN)))
                .thenReturn(json("{\"items\":[]}"), located);
        when(api.get(eq("playlistItems"), anyMap(), eq(SESSION_TOKEN)))
                .thenReturn(json("{\"items\":[]}"));
        when(api.post(eq("playlistItems"), anyMap(), eq(SESSION_TOKEN), anyMap()))
                .thenReturn(json("{\"id\":\"item\"}"));

        assertThat(result(call("create_confirmed_youtube_playlist", ref))
                .path("status").asString()).isEqualTo("RECONCILIATION_REQUIRED");
        assertThat(result(call("create_confirmed_youtube_playlist", ref))
                .path("status").asString()).isEqualTo("RECONCILIATION_REQUIRED");
        assertThat(result(call("create_confirmed_youtube_playlist", ref))
                .path("playlistUrl").asString()).isEqualTo(PLAYLIST_URL);
        verify(api, times(1)).post(eq("playlists"), anyMap(), eq(SESSION_TOKEN), anyMap());
    }

    @Test
    void uncertainInsertWaitsForReconciliationBeforeContinuing() throws Exception {
        stubCandidates();
        var proposal = result(call("propose_youtube_playlist", request("Topic")));
        approve(proposal);
        when(api.post(eq("playlists"), anyMap(), eq(SESSION_TOKEN), anyMap()))
                .thenReturn(json("{\"id\":\"PL_example\"}"));
        when(api.post(eq("playlistItems"), anyMap(), eq(SESSION_TOKEN), anyMap()))
                .thenThrow(new RecommendationException(Code.NETWORK_ERROR))
                .thenReturn(json("{\"id\":\"item-b\"}"));
        when(api.get(eq("playlistItems"), anyMap(), eq(SESSION_TOKEN)))
                .thenReturn(json("{\"items\":[]}"), json("""
                        {"items":[{"snippet":{"position":0,"resourceId":{"videoId":"AAAAAAAAAAA"}}}]}
                        """));

        var ref = reference(proposal);
        var partial = result(call("create_confirmed_youtube_playlist", ref));
        assertThat(partial.path("videos").get(0).path("status").asString()).isEqualTo("UNVERIFIED");
        assertThat(result(call("create_confirmed_youtube_playlist", ref)).path("status").asString())
                .isEqualTo("RECONCILIATION_REQUIRED");
        verify(api, times(1)).post(eq("playlistItems"), anyMap(), eq(SESSION_TOKEN), anyMap());

        assertThat(result(call("create_confirmed_youtube_playlist", ref)).path("status").asString())
                .isEqualTo("COMPLETE");
        verify(api, times(2)).post(eq("playlistItems"), anyMap(), eq(SESSION_TOKEN), anyMap());
    }

    @Test
    void seededPreviewUsesTheGivenRankWithoutSearchingOrWriting() {
        stubCandidates();
        var arguments = new java.util.HashMap<>(request("Topic"));
        arguments.put("candidateIds", java.util.List.of(SECOND, FIRST));

        var proposal = result(call("propose_youtube_playlist", arguments));
        var videos = proposal.path("proposal").path("preview").path("videos");
        assertThat(videos.get(0).path("videoId").asString()).isEqualTo(SECOND);
        assertThat(videos.get(1).path("videoId").asString()).isEqualTo(FIRST);
        verify(api, never()).get(eq("search"), anyMap(), eq(SESSION_TOKEN));
        verify(api, never()).post(anyString(), anyMap(), anyString(), anyMap());
    }

    @Test
    void requiresWriteConsentEvenAfterExplicitApproval() throws Exception {
        stubCandidates();
        consent(GoogleYoutubeTokenSource.READ_SCOPE);
        var proposal = result(call("propose_youtube_playlist", request("Topic")));
        approve(proposal);
        assertThat(call("create_confirmed_youtube_playlist", reference(proposal)).isError()).isTrue();
        verify(api, never()).post(anyString(), anyMap(), anyString(), anyMap());
    }

    @Test
    void requiresAConnectedGoogleAccountBeforeReadingEngagement() {
        account.disconnect(OWNER);

        var error = call("analyze_youtube_engagement", Map.of("earlierStart", "2026-11-01",
                "earlierEnd", "2026-11-01", "laterStart", "2026-11-02", "laterEnd", "2026-11-02"));

        assertThat(error.isError()).isTrue();
        assertThat(error.content().toString()).contains("Connect or reconnect Google");
        verifyNoInteractions(api);
    }

    @Test
    void reportsMissingYoutubeChannelBeforeSearchingOrWriting() {
        when(api.get(eq("channels"), anyMap(), eq(SESSION_TOKEN))).thenReturn(json("{\"items\":[]}"));

        var error = call("propose_youtube_playlist", request("Topic"));

        assertThat(error.isError()).isTrue();
        assertThat(error.content().toString()).contains("needs a YouTube channel");
        verify(api, never()).get(eq("search"), anyMap(), eq(SESSION_TOKEN));
        verify(api, never()).post(anyString(), anyMap(), anyString(), anyMap());
    }

    private void stubCandidates() {
        when(api.get(eq("channels"), anyMap(), eq(SESSION_TOKEN))).thenReturn(json("""
                {"items":[{"id":"UC_example"}]}
                """));
        when(api.get(eq("search"), anyMap(), eq(SESSION_TOKEN))).thenReturn(json("""
                {"items":[{"id":{"videoId":"AAAAAAAAAAA"}},{"id":{"videoId":"BBBBBBBBBBB"}}]}
                """));
        when(api.get(eq("videos"), anyMap(), eq(SESSION_TOKEN))).thenReturn(json("""
                {"items":[{"id":"BBBBBBBBBBB","snippet":{"title":"Examples","defaultAudioLanguage":"en"},
                     "contentDetails":{"duration":"PT1M"}},
                   {"id":"AAAAAAAAAAA","snippet":{"title":"<script>alert(1)</script>","defaultAudioLanguage":"en-GB"},
                     "contentDetails":{"duration":"PT2M"}}]}
                """));
    }

    private void consent(String scope) {
        var registration = registrations.findByRegistrationId("google");
        Instant now = Instant.now();
        var token = new OAuth2AccessToken(OAuth2AccessToken.TokenType.BEARER, SESSION_TOKEN,
                now, now.plusSeconds(3600), Set.of(scope));
        clients.saveAuthorizedClient(new OAuth2AuthorizedClient(registration, OWNER, token),
                UsernamePasswordAuthenticationToken.authenticated(OWNER, null, Set.of()));
        account.connect(OWNER);
    }

    private org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.OAuth2LoginRequestPostProcessor
            browser(String user) {
        return oauth2Login().clientRegistration(registrations.findByRegistrationId("google"))
                .attributes(attributes -> attributes.put("sub", user));
    }

    private void approve(JsonNode proposal) throws Exception {
        String path = URI.create(proposal.path("approvalUrl").asString()).getPath();
        mvc.perform(post(path).with(browser(OWNER)).with(csrf()).param("decision", "approve"))
                .andExpect(status().isOk());
    }

    private static Map<String, Object> request(String topic) {
        return Map.of("title", INPUT_TITLE, "topic", topic, "targetDurationSeconds", 180, "maxVideoDurationSeconds", 120,
                "preferredLanguage", "en");
    }

    private static Map<String, Object> reference(JsonNode proposal) {
        var reference = proposal.path("proposal").path("reference");
        return Map.of("proposalId", reference.path("proposalId").asString(), "revision",
                reference.path("revision").asString());
    }

    private McpSchema.CallToolResult call(String name, Map<String, Object> arguments) {
        return mcp.callTool(new McpSchema.CallToolRequest(name, arguments));
    }

    private static JsonNode result(McpSchema.CallToolResult result) {
        assertThat(result.isError()).withFailMessage("MCP tool error: %s", result.content()).isFalse();
        if (result.structuredContent() != null) {
            return JSON.valueToTree(result.structuredContent());
        }
        return json(((McpSchema.TextContent) result.content().getFirst()).text());
    }

    private static JsonNode json(String value) {
        return JSON.readTree(value);
    }
}
