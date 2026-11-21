package com.YoutubeMcp.YoutubeMcp.similarvideo;

import java.time.Duration;
import java.time.format.DateTimeParseException;
import java.util.Optional;

/**
 * Parses the ISO-8601 durations returned by the YouTube API, e.g. {@code PT1H2M3S}.
 *
 * <p>An unknown or unparsable duration is reported as empty, never as zero, so it is not
 * mistaken for a real 0-second video (BR-05).
 */
public final class DurationParser {

    private DurationParser() {
    }

    public static Optional<Duration> parse(String iso8601) {
        if (iso8601 == null || iso8601.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(Duration.parse(iso8601.trim()));
        } catch (DateTimeParseException e) {
            return Optional.empty();
        }
    }
}
