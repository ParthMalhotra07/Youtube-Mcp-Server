package com.YoutubeMcp.YoutubeMcp.similarvideo;

import java.time.Duration;

/** Parses the ISO-8601 durations returned by the YouTube API, e.g. {@code PT1H2M3S}. */
public final class DurationParser {

    private DurationParser() {
    }

    public static Duration parse(String iso8601) {
        return Duration.parse(iso8601);
    }
}
