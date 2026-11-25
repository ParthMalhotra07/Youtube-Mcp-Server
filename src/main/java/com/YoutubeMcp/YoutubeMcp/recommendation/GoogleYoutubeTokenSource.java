package com.YoutubeMcp.YoutubeMcp.recommendation;

import java.time.Clock;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.oauth2.client.OAuth2AuthorizeRequest;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;

public final class GoogleYoutubeTokenSource implements YoutubeTokenSource {
    public static final String READ_SCOPE = "https://www.googleapis.com/auth/youtube.readonly";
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
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        org.springframework.security.core.Authentication principal;
        if (authentication instanceof OAuth2AuthenticationToken oauth
                && oauth.isAuthenticated() && "google".equals(oauth.getAuthorizedClientRegistrationId())) {
            principal = oauth;
        } else if (authentication instanceof McpClientAuthentication) {
            String connectedPrincipal = connectedAccount.principalName();
            if (connectedPrincipal == null || connectedPrincipal.isBlank()) {
                throw new RecommendationException(RecommendationException.Code.AUTH_REQUIRED);
            }
            principal = UsernamePasswordAuthenticationToken.authenticated(connectedPrincipal, "local-mcp",
                    java.util.List.of());
        } else {
            throw new RecommendationException(RecommendationException.Code.AUTH_REQUIRED);
        }
        try {
            var client = manager.authorize(OAuth2AuthorizeRequest.withClientRegistrationId("google")
                    .principal(principal).build());
            if (client == null || !client.getPrincipalName().equals(principal.getName())) {
                throw new RecommendationException(RecommendationException.Code.AUTH_REQUIRED);
            }
            var token = client.getAccessToken();
            if (token.getExpiresAt() == null || !token.getExpiresAt().isAfter(clock.instant())
                    || !token.getScopes().contains(READ_SCOPE)) {
                throw new RecommendationException(RecommendationException.Code.AUTH_REQUIRED);
            }
            return token.getTokenValue();
        } catch (RuntimeException failure) {
            // OAuth libraries may include sensitive response details in exceptions.
            throw new RecommendationException(RecommendationException.Code.AUTH_REQUIRED);
        }
    }
}
