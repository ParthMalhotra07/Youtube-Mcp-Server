package com.YoutubeMcp.YoutubeMcp.recommendation;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.AuthorizedClientServiceOAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.InMemoryOAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.RefreshTokenOAuth2AuthorizedClientProvider;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.client.endpoint.RestClientRefreshTokenTokenResponseClient;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.OAuth2RefreshToken;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class YoutubeTokenRefreshTests {
    @AfterEach void cleanup() { SecurityContextHolder.clearContext(); }

    @Test
    void refreshesExpiredAccessTokenThroughSpringManager() {
        checkRefresh(false);
    }

    @Test
    void expiredTestingModeRefreshTokenRequiresReconsentAndRemovesSavedClient() {
        checkRefresh(true);
    }

    private void checkRefresh(boolean expiredRefreshToken) {
        var registration = ClientRegistration.withRegistrationId("google").clientId("synthetic-client")
                .clientSecret("synthetic-secret").authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri("http://localhost/callback").authorizationUri("https://accounts.google.com/o/oauth2/v2/auth")
                .tokenUri("https://oauth2.googleapis.com/token").scope(GoogleYoutubeTokenSource.READ_SCOPE).build();
        var registrations = new InMemoryClientRegistrationRepository(registration);
        var clients = new InMemoryOAuth2AuthorizedClientService(registrations);
        var user = new DefaultOAuth2User(Set.of(), Map.of("sub", "synthetic-account"), "sub");
        var authentication = new OAuth2AuthenticationToken(user, Set.of(), "google");
        SecurityContextHolder.getContext().setAuthentication(authentication);
        var oldToken = new OAuth2AccessToken(OAuth2AccessToken.TokenType.BEARER, "synthetic-old-token",
                Instant.now().minusSeconds(7200), Instant.now().minusSeconds(3600), Set.of(GoogleYoutubeTokenSource.READ_SCOPE));
        clients.saveAuthorizedClient(new OAuth2AuthorizedClient(registration, authentication.getName(), oldToken,
                new OAuth2RefreshToken("synthetic-refresh-token", Instant.now().minusSeconds(7200))), authentication);

        var builder = RestClient.builder().messageConverters(converters -> {
            converters.clear();
            converters.add(new org.springframework.http.converter.FormHttpMessageConverter());
            converters.add(new org.springframework.security.oauth2.core.http.converter.OAuth2AccessTokenResponseHttpMessageConverter());
        }).defaultStatusHandler(new org.springframework.security.oauth2.client.http.OAuth2ErrorResponseErrorHandler());
        var server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://oauth2.googleapis.com/token"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("grant_type=refresh_token")))
                .andRespond(expiredRefreshToken
                    ? withBadRequest().contentType(MediaType.APPLICATION_JSON).body("{\"error\":\"invalid_grant\",\"error_description\":\"sensitive-details\"}")
                    : withSuccess("{\"access_token\":\"synthetic-new-token\",\"token_type\":\"Bearer\",\"expires_in\":3600}", MediaType.APPLICATION_JSON));
        var responseClient = new RestClientRefreshTokenTokenResponseClient();
        responseClient.setRestClient(builder.build());
        var provider = new RefreshTokenOAuth2AuthorizedClientProvider();
        provider.setAccessTokenResponseClient(responseClient);
        var manager = new AuthorizedClientServiceOAuth2AuthorizedClientManager(registrations, clients);
        manager.setAuthorizedClientProvider(provider);
        var source = new GoogleYoutubeTokenSource(manager, Clock.systemUTC());
        if (expiredRefreshToken) {
            var error = assertThrows(RecommendationException.class, source::accessToken);
            assertEquals(RecommendationException.Code.AUTH_REQUIRED, error.code());
            assertNull(error.getCause());
            assertFalse(error.toString().contains("sensitive"));
            assertNull(clients.loadAuthorizedClient("google", authentication.getName()));
        } else {
            assertEquals("synthetic-new-token", source.accessToken());
            assertEquals("synthetic-new-token", clients.loadAuthorizedClient("google", authentication.getName()).getAccessToken().getTokenValue());
        }
        server.verify();
    }
}
