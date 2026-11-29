package com.YoutubeMcp.YoutubeMcp.similarvideo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/** Cache lifetimes: defaults, the 24-hour limit (SRS 6.1), and startup failure on a bad setting. */
class CacheConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(SimilarVideoConfiguration.class)
            .withPropertyValues("youtube.api-key=test-key");

    @Test
    void defaultsAreSixHoursAndThirtyMinutes() {
        CacheProperties properties = new CacheProperties(null, null);

        assertThat(properties.ttl()).isEqualTo(Duration.ofHours(6));
        assertThat(properties.unavailableTtl()).isEqualTo(Duration.ofMinutes(30));
    }

    @Test
    void theUnavailableLifetimeDefaultsToNoMoreThanTheMainOne() {
        assertThat(new CacheProperties(Duration.ofMinutes(10), null).unavailableTtl()).isEqualTo(Duration.ofMinutes(10));
    }

    @Test
    void exactlyTwentyFourHoursIsAllowed() {
        assertThat(new CacheProperties(Duration.ofHours(24), null).ttl()).isEqualTo(Duration.ofHours(24));
    }

    @Test
    void moreThanTwentyFourHoursIsRejected() {
        assertThatThrownBy(() -> new CacheProperties(Duration.ofHours(24).plusSeconds(1), null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("24 hours");
    }

    @Test
    void aZeroOrNegativeLifetimeIsRejected() {
        assertThatThrownBy(() -> new CacheProperties(Duration.ZERO, null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new CacheProperties(Duration.ofMinutes(-1), null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new CacheProperties(null, Duration.ZERO)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void theUnavailableLifetimeCannotBeLongerThanTheMainOne() {
        assertThatThrownBy(() -> new CacheProperties(Duration.ofHours(1), Duration.ofHours(2)))
                .hasMessageContaining("unavailable-ttl");
    }

    @Test
    void theApplicationStartsWithCustomLifetimes() {
        runner.withPropertyValues("youtube.cache.ttl=2h", "youtube.cache.unavailable-ttl=5m").run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context.getBean(CacheProperties.class).ttl()).isEqualTo(Duration.ofHours(2));
            assertThat(context.getBean(CacheProperties.class).unavailableTtl()).isEqualTo(Duration.ofMinutes(5));
            assertThat(context.getBean(YouTubeProvider.class)).isInstanceOf(CachingYouTubeProvider.class);
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {"youtube.cache.ttl=25h", "youtube.cache.ttl=0s", "youtube.cache.unavailable-ttl=7h"})
    void aBadLifetimeStopsStartup(String setting) {
        runner.withPropertyValues(setting).run(context -> assertThat(context).hasFailed());
    }
}
