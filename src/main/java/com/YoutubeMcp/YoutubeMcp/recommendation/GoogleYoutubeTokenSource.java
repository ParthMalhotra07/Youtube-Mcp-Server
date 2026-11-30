package com.YoutubeMcp.YoutubeMcp.recommendation;

import java.time.Clock;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.oauth2.client.OAuth2AuthorizeRequest;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;

public final class GoogleYoutubeTokenSource implements YoutubeTokenSource {
    public static final String READ_SCOPE = "https://www.googleapis.com/auth/youtube.readonly";
    public static final String WRITE_SCOPE = "https://www.googleapis.com/auth/youtube.force-ssl";
    private final OAuth2AuthorizedClientManager manager;
    private final Clock clock;
    private final ConnectedYoutubeAccount connectedAccount;

    public GoogleYoutubeTokenSource(OAuth2AuthorizedClientManager manager, Clock clock) {
        this(manager, clock, new ConnectedYoutubeAccount());
    }

    public GoogleYoutubeTokenSource(OAuth2AuthorizedClientManager manager, Clock clock,
                                    ConnectedYoutubeAccount connectedAccount) {
        this.manager = manager;
        this.clock = clock;
        this.connectedAccount = connectedAccount;
    }

    @Override
    public String accessToken() {
        return authorize(currentPrincipal(), false);
    }

    public String principalName() {
        return currentPrincipal().getName();
    }

    public String accessFor(String expectedPrincipal, boolean write) {
        var principal = currentPrincipal();
        if (!principal.getName().equals(expectedPrincipal)) {
            throw new RecommendationException(RecommendationException.Code.AUTH_REQUIRED);
        }
        return authorize(principal, write);
    }

    private Authentication currentPrincipal() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof OAuth2AuthenticationToken oauth
                && oauth.isAuthenticated() && "google".equals(oauth.getAuthorizedClientRegistrationId())) {
            return oauth;
        } else if (authentication instanceof McpClientAuthentication) {
            String connectedPrincipal = connectedAccount.principalName();
            if (connectedPrincipal == null || connectedPrincipal.isBlank()) {
                throw new RecommendationException(RecommendationException.Code.AUTH_REQUIRED);
            }
            return UsernamePasswordAuthenticationToken.authenticated(connectedPrincipal, "local-mcp",
                    java.util.List.of());
        } else {
            throw new RecommendationException(RecommendationException.Code.AUTH_REQUIRED);
        }
    }

    private String authorize(Authentication principal, boolean write) {
        org.springframework.security.oauth2.core.OAuth2AccessToken token;
        try {
            var client = manager.authorize(OAuth2AuthorizeRequest.withClientRegistrationId("google")
                    .principal(principal).build());
            if (client == null || !client.getPrincipalName().equals(principal.getName())) {
                throw new RecommendationException(RecommendationException.Code.AUTH_REQUIRED);
            }
            token = client.getAccessToken();
        } catch (RuntimeException failure) {
            // OAuth libraries may include sensitive response details in exceptions.
            throw new RecommendationException(RecommendationException.Code.AUTH_REQUIRED);
        }
        if (token.getExpiresAt() == null || !token.getExpiresAt().isAfter(clock.instant())) {
            throw new RecommendationException(RecommendationException.Code.AUTH_REQUIRED);
        }
        var scopes = token.getScopes();
        boolean canWrite = scopes.contains(WRITE_SCOPE) || scopes.contains("https://www.googleapis.com/auth/youtube");
        if (write && !canWrite) {
            throw new RecommendationException(RecommendationException.Code.WRITE_CONSENT_REQUIRED);
        }
        if (!canWrite && !scopes.contains(READ_SCOPE)) {
            throw new RecommendationException(RecommendationException.Code.AUTH_REQUIRED);
        }
        return token.getTokenValue();
    }
}
