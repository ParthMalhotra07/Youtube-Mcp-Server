package com.YoutubeMcp.YoutubeMcp.recommendation;

import com.YoutubeMcp.YoutubeMcp.playlist.PlaylistWorkflow;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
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
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;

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
    GoogleYoutubeTokenSource youtubeTokenSource(OAuth2AuthorizedClientManager manager,
                                         ConnectedYoutubeAccount connectedAccount) {
        return new GoogleYoutubeTokenSource(manager, Clock.systemUTC(), connectedAccount);
    }

    @Bean
    ConnectedYoutubeAccount connectedYoutubeAccount() {
        return new ConnectedYoutubeAccount();
    }

    @Bean
    AuthenticationSuccessHandler youtubeLoginSuccessHandler(ConnectedYoutubeAccount connectedAccount) {
        return (request, response, authentication) -> {
            connectedAccount.connect(authentication.getName());
            response.setStatus(200);
            response.setContentType("text/plain;charset=UTF-8");
            response.setHeader("Cache-Control", "no-store");
            response.getWriter().write("Google account connected. You can close this tab.");
        };
    }

    @Bean
    AuthenticationFailureHandler youtubeLoginFailureHandler() {
        return (request, response, exception) -> {
            String code = exception instanceof OAuth2AuthenticationException oauth
                    ? oauth.getError().getErrorCode() : "unknown";
            String message = switch (code) {
                case "authorization_request_not_found", "invalid_state_parameter" ->
                    "Login session was lost or expired. Start a fresh sign-in in the same browser using localhost.";
                case "invalid_client", "invalid_token_response", "invalid_grant" ->
                    "Google token exchange failed. Check that the client ID and secret belong to the same Web application client.";
                case "invalid_id_token", "invalid_user_info_response", "missing_signature_verifier" ->
                    "Google identity verification failed. Check server time and connectivity, then retry.";
                case "access_denied" -> "Google access was declined. Start sign-in again if you want to connect.";
                default -> "Google sign-in failed. Check local configuration and start a fresh sign-in.";
            };
            // Write directly: sendError would dispatch to protected /error and can restart login.
            response.setStatus(401);
            response.setContentType("text/plain;charset=UTF-8");
            response.setHeader("Cache-Control", "no-store");
            response.getWriter().write(message);
        };
    }

    @Bean
    SecurityFilterChain youtubeSecurity(HttpSecurity http, ClientRegistrationRepository registrations,
                                        OAuth2AuthorizedClientService clients,
                                        ConnectedYoutubeAccount connectedAccount,
                                        YoutubeAccountReader accountReader,
                                        AuthenticationSuccessHandler youtubeLoginSuccessHandler,
                                        AuthenticationFailureHandler youtubeLoginFailureHandler,
                                        PlaylistWorkflow playlistWorkflow,
                                        @org.springframework.beans.factory.annotation.Value("${YOUTUBE_MCP_TOKEN:}") String mcpToken)
            throws Exception {
        var resolver = new DefaultOAuth2AuthorizationRequestResolver(registrations, "/oauth2/authorization");
        resolver.setAuthorizationRequestCustomizer(builder -> builder.additionalParameters(params -> {
            params.put("access_type", "offline");
            params.put("prompt", "consent");
        }));
        http.addFilterBefore(new McpBearerTokenFilter(mcpToken), AnonymousAuthenticationFilter.class);
        http.authorizeHttpRequests(auth -> auth
                .requestMatchers("/mcp").hasRole("MCP_CLIENT")
                .requestMatchers("/oauth2/**", "/login/**").permitAll()
                .anyRequest().authenticated())
            .csrf(csrf -> csrf.ignoringRequestMatchers("/mcp"))
            .requestCache(cache -> cache.disable())
            .exceptionHandling(exceptions -> exceptions.defaultAuthenticationEntryPointFor(
                    new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED),
                    request -> "/mcp".equals(request.getServletPath())))
            .oauth2Login(login -> login.authorizedClientService(clients)
                .authorizationEndpoint(endpoint -> endpoint.authorizationRequestResolver(resolver))
                .successHandler(youtubeLoginSuccessHandler)
                .failureHandler(youtubeLoginFailureHandler))
            .logout(logout -> logout.addLogoutHandler((request, response, authentication) -> {
                if (authentication instanceof OAuth2AuthenticationToken oauth) {
                    clients.removeAuthorizedClient(oauth.getAuthorizedClientRegistrationId(), oauth.getName());
                    connectedAccount.disconnect(oauth.getName());
                    accountReader.clearCandidateCache();
                    playlistWorkflow.disconnect(oauth.getName());
                }
            }).logoutSuccessHandler((request, response, authentication) -> response.setStatus(204)));
        // CSRF remains enabled, including on POST /logout.
        return http.build();
    }
}
