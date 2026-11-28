package com.YoutubeMcp.YoutubeMcp.recommendation;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class YoutubeHttpApiTests {
    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final YoutubeHttpApi api = new YoutubeHttpApi(builder.build(), new ObjectMapper());

    @Test
    void sendsBearerInHeaderAndOnlyUsesOfficialReadEndpoint() {
        server.expect(requestTo("https://www.googleapis.com/youtube/v3/videos?myRating=like"))
                .andExpect(method(HttpMethod.GET)).andExpect(header("Authorization", "Bearer synthetic-token"))
                .andRespond(withSuccess("{\"items\":[]}", MediaType.APPLICATION_JSON));
        assertTrue(api.get("videos", Map.of("myRating", "like"), "synthetic-token").path("items").isEmpty());
        assertThrows(IllegalArgumentException.class, () -> api.get("https://untrusted.example", Map.of(), "synthetic-token"));
        server.verify();
    }

    @Test
    void sendsPlaylistWriteAsJsonToTheOfficialEndpoint() {
        server.expect(requestTo("https://www.googleapis.com/youtube/v3/playlists?part=snippet"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer synthetic-token"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().json("""
                        {"snippet":{"title":"Example"},"status":{"privacyStatus":"private"}}
                        """))
                .andRespond(withSuccess("{\"id\":\"PL_example\"}", MediaType.APPLICATION_JSON));

        var response = api.post("playlists", Map.of("part", "snippet"), "synthetic-token",
                Map.of("snippet", Map.of("title", "Example"), "status", Map.of("privacyStatus", "private")));
        assertEquals("PL_example", response.path("id").asString());
        assertThrows(IllegalArgumentException.class,
                () -> api.post("videos", Map.of(), "synthetic-token", Map.of()));
        server.verify();
    }

    @Test
    void mapsErrorsWithoutLeakingGoogleResponseMessages() {
        check(403, "quotaExceeded", RecommendationException.Code.QUOTA_EXCEEDED);
        check(403, "youtubeSignupRequired", RecommendationException.Code.NO_YOUTUBE_CHANNEL);
        check(401, "youtubeSignupRequired", RecommendationException.Code.NO_YOUTUBE_CHANNEL);
        check(403, "insufficientPermissions", RecommendationException.Code.AUTH_REQUIRED);
        check(401, "authError", RecommendationException.Code.AUTH_REQUIRED);
        check(429, "rateLimitExceeded", RecommendationException.Code.RATE_LIMITED);
        check(403, "forbidden", RecommendationException.Code.SOURCE_INACCESSIBLE);
        check(404, "playlistNotFound", RecommendationException.Code.SOURCE_INACCESSIBLE);
        check(400, "playlistOperationUnsupported", RecommendationException.Code.SOURCE_INACCESSIBLE);
        check(503, "backendError", RecommendationException.Code.UPSTREAM_UNAVAILABLE);
    }

    @Test
    void rejectsMalformedSuccessAndSanitisesNetworkFailure() {
        server.expect(anything()).andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));
        assertEquals(RecommendationException.Code.INVALID_RESPONSE,
                assertThrows(RecommendationException.class, () -> api.get("videos", Map.of(), "synthetic-token")).code());
        server.reset();
        server.expect(anything()).andRespond(withException(new java.io.IOException("sensitive-network-details")));
        var error = assertThrows(RecommendationException.class, () -> api.get("videos", Map.of(), "synthetic-token"));
        assertEquals(RecommendationException.Code.NETWORK_ERROR, error.code());
        assertNull(error.getCause());
        assertFalse(error.toString().contains("sensitive"));
    }

    private void check(int status, String reason, RecommendationException.Code expected) {
        server.reset();
        server.expect(anything()).andRespond(withStatus(HttpStatus.valueOf(status)).contentType(MediaType.APPLICATION_JSON)
                .body("{\"error\":{\"message\":\"sensitive-account-data\",\"errors\":[{\"reason\":\"" + reason + "\"}]}}"));
        var error = assertThrows(RecommendationException.class, () -> api.get("videos", Map.of(), "synthetic-token"));
        assertEquals(expected, error.code());
        assertNull(error.getCause());
        assertFalse(error.toString().contains("sensitive-account-data"));
        server.verify();
    }
}
