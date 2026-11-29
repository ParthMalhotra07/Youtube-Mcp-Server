package com.YoutubeMcp.YoutubeMcp.similarvideo;

import java.time.Duration;

/** Formats a video length for people: {@code mm:ss} under an hour, {@code h:mm:ss} from an hour up. */
public final class DurationFormat {

    private DurationFormat() {
    }

    public static String clock(Duration duration) {
        long total = duration.toSeconds();
        long hours = total / 3600;
        long minutes = (total % 3600) / 60;
        long seconds = total % 60;
        return hours > 0
                ? String.format("%d:%02d:%02d", hours, minutes, seconds)
                : String.format("%02d:%02d", minutes, seconds);
    }
}
