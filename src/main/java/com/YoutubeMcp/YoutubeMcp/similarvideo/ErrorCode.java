package com.YoutubeMcp.YoutubeMcp.similarvideo;

/** Machine-readable error codes for similar-video discovery (SRS 3.1). */
public enum ErrorCode {
    EMPTY_INPUT("No video URL or ID was provided."),
    INPUT_TOO_LONG("The video URL or ID is too long."),
    UNSUPPORTED_URL("Only https://youtube.com, youtu.be, m.youtube.com and music.youtube.com links are supported."),
    INVALID_VIDEO_ID("A YouTube video ID must be exactly 11 characters: letters, digits, '-' or '_'.");

    private final String message;

    ErrorCode(String message) {
        this.message = message;
    }

    public String message() {
        return message;
    }
}
