package com.YoutubeMcp.YoutubeMcp.recommendation;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.client.AuthorizedClientServiceOAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.InMemoryOAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientProviderBuilder;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;

/** Opt-in until the team supplies Google OAuth client credentials. */
@Configuration
@Profile("youtube")
public class YoutubeOAuthConfiguration {
    @Bean
    OAuth2AuthorizedClientService youtubeAuthorizedClients(ClientRegistrationRepository registrations) {
        // Tokens are kept in process memory only, never persisted as plaintext.
        return new InMemoryOAuth2AuthorizedClientService(registrations);
    }

    @Bean
    OAuth2AuthorizedClientManager youtubeClientManager(ClientRegistrationRepository registrations,
                                                      OAuth2AuthorizedClientService clients) {
        var manager = new AuthorizedClientServiceOAuth2AuthorizedClientManager(registrations, clients);
        manager.setAuthorizedClientProvider(OAuth2AuthorizedClientProviderBuilder.builder().refreshToken().build());
        return manager;
    }

    @Bean
    YoutubeTokenSource youtubeTokenSource(OAuth2AuthorizedClientManager manager) {
        return new GoogleYoutubeTokenSource(manager, Clock.systemUTC());
    }

    @Bean
    AuthenticationSuccessHandler youtubeLoginSuccessHandler() {
        return (request, response, authentication) -> {
            response.setStatus(200);
            response.setContentType("text/plain;charset=UTF-8");
            response.setHeader("Cache-Control", "no-store");
            response.getWriter().write("Google account connected. You can close this tab.");
        };
    }

    @Bean
    SecurityFilterChain youtubeSecurity(HttpSecurity http, ClientRegistrationRepository registrations,
                                        OAuth2AuthorizedClientService clients,
                                        AuthenticationSuccessHandler youtubeLoginSuccessHandler) throws Exception {
        var resolver = new DefaultOAuth2AuthorizationRequestResolver(registrations, "/oauth2/authorization");
        resolver.setAuthorizationRequestCustomizer(builder -> builder.additionalParameters(params -> {
            params.put("access_type", "offline");
            params.put("prompt", "consent");
        }));
        http.authorizeHttpRequests(auth -> auth
                .requestMatchers("/oauth2/**", "/login/**").permitAll().anyRequest().authenticated())
            .requestCache(cache -> cache.disable())
            .oauth2Login(login -> login.authorizedClientService(clients)
                .authorizationEndpoint(endpoint -> endpoint.authorizationRequestResolver(resolver))
                .successHandler(youtubeLoginSuccessHandler)
                .failureHandler((request, response, exception) -> response.sendError(401, "Google consent failed. Reconnect.")))
            .logout(logout -> logout.addLogoutHandler((request, response, authentication) -> {
                if (authentication instanceof OAuth2AuthenticationToken oauth) {
                    clients.removeAuthorizedClient(oauth.getAuthorizedClientRegistrationId(), oauth.getName());
                }
            }).logoutSuccessHandler((request, response, authentication) -> response.setStatus(204)));
        // CSRF remains enabled, including on POST /logout.
        return http.build();
    }
}
