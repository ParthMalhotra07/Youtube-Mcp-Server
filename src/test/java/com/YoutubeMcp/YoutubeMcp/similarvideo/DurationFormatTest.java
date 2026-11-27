package com.YoutubeMcp.YoutubeMcp.similarvideo;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DurationFormatTest {

    @ParameterizedTest
    @CsvSource({
            "0, 00:00",
            "5, 00:05",
            "59, 00:59",
            "60, 01:00",
            "330, 05:30",
            "3599, 59:59",
            "3600, 1:00:00",
            "3725, 1:02:05",
            "36000, 10:00:00",
            "90001, 25:00:01"
    })
    void formatsMinutesAndSecondsAndAddsHoursFromOneHour(long seconds, String expected) {
        assertThat(DurationFormat.clock(Duration.ofSeconds(seconds))).isEqualTo(expected);
    }
}
