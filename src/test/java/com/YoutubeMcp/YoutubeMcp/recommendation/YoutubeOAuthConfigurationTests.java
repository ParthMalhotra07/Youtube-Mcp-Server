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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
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
    @Autowired org.springframework.security.web.authentication.AuthenticationSuccessHandler loginSuccessHandler;

    @Test
    void successfulLoginShowsVisibleConfirmationWithoutAccountDetails() throws Exception {
        var response = new org.springframework.mock.web.MockHttpServletResponse();
        loginSuccessHandler.onAuthenticationSuccess(new org.springframework.mock.web.MockHttpServletRequest(), response, null);
        assertEquals(200, response.getStatus());
        assertEquals("no-store", response.getHeader("Cache-Control"));
        assertEquals("text/plain;charset=UTF-8", response.getContentType());
        assertEquals("Google account connected. You can close this tab.", response.getContentAsString());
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
