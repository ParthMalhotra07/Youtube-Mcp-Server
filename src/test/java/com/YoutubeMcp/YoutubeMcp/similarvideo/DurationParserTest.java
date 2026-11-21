package com.YoutubeMcp.YoutubeMcp.similarvideo;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class DurationParserTest {

    @ParameterizedTest
    @CsvSource({
            "PT0S, 0",
            "PT59S, 59",
            "PT1M, 60",
            "PT1H, 3600",
            "PT1H2M3S, 3723",
            "PT10M30S, 630",
            "P0D, 0",
            "P1DT1H, 90000"
    })
    void parsesValidDurations(String iso, long seconds) {
        assertThat(DurationParser.parse(iso)).contains(Duration.ofSeconds(seconds));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "garbage", "1:02:03", "PT", "PTxyz", "-", "PT1H2M3"})
    void unparsableDurationIsEmptyNeverZero(String iso) {
        assertThat(DurationParser.parse(iso)).isEmpty();
    }

    @Test
    void toleratesSurroundingWhitespace() {
        assertThat(DurationParser.parse(" PT1M ")).contains(Duration.ofMinutes(1));
    }
}
