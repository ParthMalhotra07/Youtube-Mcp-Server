package com.YoutubeMcp.YoutubeMcp.recommendation;

import java.time.Instant;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
    "youtube.api-key=synthetic-feature-test-key",
    "spring.security.oauth2.client.registration.google.client-id=synthetic-client",
    "spring.security.oauth2.client.registration.google.client-secret=synthetic-secret"
})
@ActiveProfiles("youtube")
@AutoConfigureMockMvc
class YoutubeOAuthConfigurationTests {
    @Autowired MockMvc mvc;
    @Autowired ClientRegistrationRepository registrations;
    @Autowired OAuth2AuthorizedClientService clients;
    @Autowired YoutubeAccountReader reader;
    @Autowired ConnectedYoutubeAccount connectedAccount;
    @Autowired org.springframework.security.web.authentication.AuthenticationSuccessHandler loginSuccessHandler;
    @Autowired org.springframework.security.web.authentication.AuthenticationFailureHandler loginFailureHandler;

    @Test
    void callbackWithoutSavedSessionShowsErrorInsteadOfRestartingLogin() throws Exception {
        var response = mvc.perform(get("/login/oauth2/code/google")
                .param("code", "synthetic-code").param("state", "missing-session"))
                .andExpect(status().isUnauthorized()).andReturn().getResponse();
        assertNull(response.getRedirectedUrl());
        assertNull(response.getErrorMessage()); // No servlet /error dispatch.
        assertTrue(response.getContentAsString().contains("session was lost or expired"));
        assertEquals("no-store", response.getHeader("Cache-Control"));
    }

    @Test
    void tokenExchangeFailureShowsSafeAdviceWithoutUpstreamDetails() throws Exception {
        var response = new org.springframework.mock.web.MockHttpServletResponse();
        var error = new org.springframework.security.oauth2.core.OAuth2Error("invalid_token_response",
                "sensitive-provider-details", "https://untrusted.example");
        loginFailureHandler.onAuthenticationFailure(new org.springframework.mock.web.MockHttpServletRequest(), response,
                new org.springframework.security.oauth2.core.OAuth2AuthenticationException(error));
        assertEquals(401, response.getStatus());
        assertNull(response.getErrorMessage());
        assertTrue(response.getContentAsString().contains("same Web application client"));
        assertFalse(response.getContentAsString().contains("sensitive-provider-details"));
        assertFalse(response.getContentAsString().contains("untrusted.example"));
    }

    @Test
    void successfulLoginShowsVisibleConfirmationWithoutAccountDetails() throws Exception {
        var response = new org.springframework.mock.web.MockHttpServletResponse();
        var authentication = new TestingAuthenticationToken("demo-account", "", "ROLE_USER");
        loginSuccessHandler.onAuthenticationSuccess(new org.springframework.mock.web.MockHttpServletRequest(), response, authentication);
        assertEquals(200, response.getStatus());
        assertEquals("no-store", response.getHeader("Cache-Control"));
        assertEquals("text/plain;charset=UTF-8", response.getContentType());
        assertEquals("Google account connected. You can close this tab.", response.getContentAsString());
        assertEquals("demo-account", connectedAccount.principalName());
    }

    @Test
    void startsConsentWithReadonlyScopeAndOfflineAccess() throws Exception {
        var response = mvc.perform(get("/oauth2/authorization/google")).andExpect(status().is3xxRedirection())
                .andReturn().getResponse();
        var redirect = response.getRedirectedUrl();
        assertNotNull(redirect);
        assertTrue(redirect.startsWith("https://accounts.google.com/"));
        assertTrue(redirect.contains("youtube.readonly"));
        assertTrue(redirect.contains("access_type=offline"));
        assertTrue(redirect.contains("prompt=consent"));
        assertTrue(redirect.contains("state="));
        assertFalse(redirect.contains("synthetic-secret"));
        assertNotNull(reader); // The complete read service is wired in this profile.
    }

    @Test
    void unauthenticatedMcpRequestReturnsUnauthorizedInsteadOfRedirectingToOauth() throws Exception {
        mvc.perform(post("/mcp").contentType("application/json")
                        .content("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\",\"params\":{}}"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().doesNotExist("Location"));
    }

    @Test
    void googleBrowserSessionAloneCannotCallTheMcpEndpoint() throws Exception {
        var registration = registrations.findByRegistrationId("google");
        mvc.perform(post("/mcp").with(oauth2Login().clientRegistration(registration))
                        .contentType("application/json")
                        .content("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\",\"params\":{}}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void logoutRequiresCsrfAndDeletesOnlyCurrentAccountsTokens() throws Exception {
        var registration = registrations.findByRegistrationId("google");
        var principal = oauth2Login().clientRegistration(registration).attributes(attrs -> attrs.put("sub", "account-a"));
        var token = new OAuth2AccessToken(OAuth2AccessToken.TokenType.BEARER, "synthetic-token",
                Instant.now(), Instant.now().plusSeconds(3600), Set.of(GoogleYoutubeTokenSource.READ_SCOPE));
        clients.saveAuthorizedClient(new OAuth2AuthorizedClient(registration, "account-a", token),
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken("account-a", null, Set.of()));
        clients.saveAuthorizedClient(new OAuth2AuthorizedClient(registration, "account-b", token),
                new org.springframework.security.authentication.UsernamePasswordAuthenticationToken("account-b", null, Set.of()));
        mvc.perform(post("/logout").with(principal)).andExpect(status().isForbidden());
        assertNotNull(clients.loadAuthorizedClient("google", "account-a"));
        mvc.perform(post("/logout").with(principal).with(csrf())).andExpect(status().isNoContent());
        assertNull(clients.loadAuthorizedClient("google", "account-a"));
        assertNotNull(clients.loadAuthorizedClient("google", "account-b"));
        clients.removeAuthorizedClient("google", "account-b");
    }
}
