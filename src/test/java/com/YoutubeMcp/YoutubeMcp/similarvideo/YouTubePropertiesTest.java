package com.YoutubeMcp.YoutubeMcp.similarvideo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class YouTubePropertiesTest {

    @Test
    void timeoutsDefaultWhenNotConfigured() {
        YouTubeProperties properties = new YouTubeProperties("key", null, null);

        assertThat(properties.connectTimeout()).isEqualTo(Duration.ofSeconds(5));
        assertThat(properties.readTimeout()).isEqualTo(Duration.ofSeconds(10));
    }

    @Test
    void configuredTimeoutsAreKept() {
        YouTubeProperties properties = new YouTubeProperties("key", Duration.ofSeconds(1), Duration.ofSeconds(2));

        assertThat(properties.connectTimeout()).isEqualTo(Duration.ofSeconds(1));
        assertThat(properties.readTimeout()).isEqualTo(Duration.ofSeconds(2));
    }

    @Test
    void toStringNeverShowsTheKey() {
        String text = new YouTubeProperties("AIza-super-secret-value", null, null).toString();

        assertThat(text).doesNotContain("AIza-super-secret-value").contains("<redacted>");
    }

    @Test
    void toStringShowsWhenKeyIsUnset() {
        assertThat(new YouTubeProperties(null, null, null).toString()).contains("<unset>");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t"})
    void startupFailsFastWithoutAKey(String key) {
        SimilarVideoConfiguration configuration = new SimilarVideoConfiguration();

        assertThatThrownBy(() -> configuration.youTubeCredentials(new YouTubeProperties(key, null, null)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("YOUTUBE_API_KEY");
    }

    @Test
    void providerIsCreatedWhenAKeyIsPresent() {
        SimilarVideoConfiguration configuration = new SimilarVideoConfiguration();

        YouTubeProperties properties = new YouTubeProperties("test-key", null, null);

        QuotaTracker quota = new QuotaTracker(10_000, java.time.Clock.systemUTC());

        assertThat(configuration.youTubeProvider(configuration.youTubeCredentials(properties), properties, quota,
                new CacheProperties(null, null)))
                .isInstanceOf(CachingYouTubeProvider.class);
    }

    @Test
    void failFastMessageNeverContainsAKeyValue() {
        SimilarVideoConfiguration configuration = new SimilarVideoConfiguration();

        assertThatThrownBy(() -> configuration.youTubeCredentials(new YouTubeProperties("  ", null, null)))
                .hasMessageNotContaining("AIza");
    }
}
