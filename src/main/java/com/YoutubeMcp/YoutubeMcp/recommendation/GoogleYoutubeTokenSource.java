package com.YoutubeMcp.YoutubeMcp.recommendation;

import java.time.Clock;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.OAuth2AuthorizeRequest;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;

public final class GoogleYoutubeTokenSource implements YoutubeTokenSource {
    public static final String READ_SCOPE = "https://www.googleapis.com/auth/youtube.readonly";
    private final OAuth2AuthorizedClientManager manager;
    private final Clock clock;

    public GoogleYoutubeTokenSource(OAuth2AuthorizedClientManager manager, Clock clock) {
        this.manager = manager;
        this.clock = clock;
    }

    @Override
    public String accessToken() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (!(authentication instanceof OAuth2AuthenticationToken oauth)
                || !oauth.isAuthenticated() || !"google".equals(oauth.getAuthorizedClientRegistrationId())) {
            throw new RecommendationException(RecommendationException.Code.AUTH_REQUIRED);
        }
        try {
            var client = manager.authorize(OAuth2AuthorizeRequest.withClientRegistrationId("google")
                    .principal(oauth).build());
            if (client == null || !client.getPrincipalName().equals(oauth.getName())) {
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
