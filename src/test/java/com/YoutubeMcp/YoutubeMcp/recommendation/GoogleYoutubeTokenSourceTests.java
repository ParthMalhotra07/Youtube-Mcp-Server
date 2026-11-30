package com.YoutubeMcp.YoutubeMcp.recommendation;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class GoogleYoutubeTokenSourceTests {
    private final Instant now = Instant.parse("2026-11-21T06:00:00Z");
    private final OAuth2AuthorizedClientManager manager = mock(OAuth2AuthorizedClientManager.class);
    private final GoogleYoutubeTokenSource source = new GoogleYoutubeTokenSource(manager, Clock.fixed(now, ZoneOffset.UTC));

    @AfterEach
    void clearContext() { SecurityContextHolder.clearContext(); }

    @Test
    void rejectsAnonymousBeforeCallingOauth() {
        assertAuthRequired();
        verifyNoInteractions(manager);
    }

    @Test
    void resolvesOnlyTheLoggedInAccount() {
        login();
        when(manager.authorize(any())).thenAnswer(call -> {
            org.springframework.security.oauth2.client.OAuth2AuthorizeRequest request = call.getArgument(0);
            assertEquals("account-a", request.getPrincipal().getName());
            return client("account-a", Set.of(GoogleYoutubeTokenSource.READ_SCOPE), now.plusSeconds(60));
        });
        assertEquals("synthetic-access-token", source.accessToken());
    }

    @Test
    void rejectsWrongAccountMissingScopeAndExpiredToken() {
        login();
        when(manager.authorize(any())).thenReturn(client("account-b", Set.of(GoogleYoutubeTokenSource.READ_SCOPE), now.plusSeconds(60)));
        assertAuthRequired();
        when(manager.authorize(any())).thenReturn(client("account-a", Set.of("openid"), now.plusSeconds(60)));
        assertAuthRequired();
        when(manager.authorize(any())).thenReturn(client("account-a", Set.of(GoogleYoutubeTokenSource.READ_SCOPE), now.minusSeconds(1)));
        assertAuthRequired();
    }

    @Test
    void sanitisesRefreshFailures() {
        login();
        when(manager.authorize(any())).thenThrow(new IllegalStateException("sensitive-upstream-body"));
        var error = assertThrows(RecommendationException.class, source::accessToken);
        assertFalse(error.toString().contains("sensitive"));
        assertNull(error.getCause());
    }

    private void assertAuthRequired() {
        assertEquals(RecommendationException.Code.AUTH_REQUIRED,
                assertThrows(RecommendationException.class, source::accessToken).code());
    }

    private void login() {
        var user = new DefaultOAuth2User(Set.of(), Map.of("sub", "account-a"), "sub");
        SecurityContextHolder.getContext().setAuthentication(new OAuth2AuthenticationToken(user, Set.of(), "google"));
    }

    private OAuth2AuthorizedClient client(String principal, Set<String> scopes, Instant expires) {
        var registration = ClientRegistration.withRegistrationId("google").clientId("synthetic-client")
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE).redirectUri("http://localhost/callback")
                .authorizationUri("https://accounts.google.com/o/oauth2/v2/auth")
                .tokenUri("https://oauth2.googleapis.com/token").build();
        var token = new OAuth2AccessToken(OAuth2AccessToken.TokenType.BEARER, "synthetic-access-token", now.minusSeconds(3600), expires, scopes);
        return new OAuth2AuthorizedClient(registration, principal, token);
    }
}
