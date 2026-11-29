package com.YoutubeMcp.YoutubeMcp.similarvideo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class CredentialsTest {

    /** A made-up value, built at runtime so the secret scan does not mistake it for a real key. */
    private static final String KEY = String.join("-", "SYNTHETIC", "KEY", "123");

    @Test
    void apiKeyIsSentInTheGoogleKeyHeader() {
        HttpHeaders headers = new HttpHeaders();

        new ApiKeyCredentials(KEY).apply(headers);

        assertThat(headers.getFirst("x-goog-api-key")).isEqualTo(KEY);
    }

    @Test
    void applyingTwiceKeepsASingleHeaderValue() {
        HttpHeaders headers = new HttpHeaders();
        ApiKeyCredentials credentials = new ApiKeyCredentials(KEY);

        credentials.apply(headers);
        credentials.apply(headers);

        assertThat(headers.get("x-goog-api-key")).containsExactly(KEY);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t"})
    void blankKeyIsRefused(String key) {
        assertThatThrownBy(() -> new ApiKeyCredentials(key)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void theKeyIsNeverPrinted() {
        assertThat(new ApiKeyCredentials(KEY).toString()).doesNotContain(KEY).contains("<redacted>");
    }

    @Test
    void theKeyIsNeverInTheExceptionForABlankKey() {
        assertThatThrownBy(() -> new ApiKeyCredentials("  ")).hasMessageNotContaining("AIza");
    }

    @Test
    void interceptorSendsTheKeyOnEveryRequestAndNeverInTheUrl() {
        RestClient.Builder builder = RestClient.builder().baseUrl(YouTubeApiProvider.BASE_URL)
                .requestInterceptor(new CredentialsInterceptor(new ApiKeyCredentials(KEY)));
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        for (int i = 0; i < 2; i++) {
            server.expect(requestTo(Matchers.not(Matchers.containsString(KEY))))
                    .andExpect(header("x-goog-api-key", KEY))
                    .andRespond(withSuccess("{\"items\":[]}", MediaType.APPLICATION_JSON));
        }
        YouTubeApiProvider provider = new YouTubeApiProvider(builder.build());

        provider.searchVideoIds("pasta", 5);
        provider.getVideos(List.of("aaaaaaaaaaa"));

        server.verify();
    }

    @Test
    void credentialsAreReadAgainForEveryRequestSoATokenCanBeRefreshed() {
        AtomicInteger counter = new AtomicInteger();
        YouTubeCredentials rotating = headers -> headers.setBearerAuth("token-" + counter.incrementAndGet());
        RestClient.Builder builder = RestClient.builder().baseUrl(YouTubeApiProvider.BASE_URL)
                .requestInterceptor(new CredentialsInterceptor(rotating));
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(header("Authorization", "Bearer token-1"))
                .andRespond(withSuccess("{\"items\":[]}", MediaType.APPLICATION_JSON));
        server.expect(header("Authorization", "Bearer token-2"))
                .andRespond(withSuccess("{\"items\":[]}", MediaType.APPLICATION_JSON));
        YouTubeApiProvider provider = new YouTubeApiProvider(builder.build());

        provider.searchVideoIds("a", 5);
        provider.searchVideoIds("b", 5);

        server.verify();
    }
}
