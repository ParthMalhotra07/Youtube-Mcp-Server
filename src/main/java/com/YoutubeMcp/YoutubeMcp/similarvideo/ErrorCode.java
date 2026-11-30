package com.YoutubeMcp.YoutubeMcp.similarvideo;

/** Machine-readable error codes for similar-video discovery (SRS 3.1). */
public enum ErrorCode {
    EMPTY_INPUT("No video URL or ID was provided."),
    INPUT_TOO_LONG("The video URL or ID is too long."),
    UNSUPPORTED_URL("Only https://youtube.com, youtu.be, m.youtube.com and music.youtube.com links are supported."),
    INVALID_VIDEO_ID("A YouTube video ID must be exactly 11 characters: letters, digits, '-' or '_'."),

    VIDEO_UNAVAILABLE("The video is private, deleted or unavailable."),
    QUOTA_EXCEEDED("The YouTube API daily quota is used up. Try again after it resets."),
    QUOTA_BUDGET_EXCEEDED("This request would exceed the server's daily YouTube API quota budget. Try again after it resets."),
    RATE_LIMITED("YouTube is rate limiting requests. Try again shortly."),
    API_KEY_INVALID("The server's YouTube API key was rejected as invalid or expired. The server administrator "
            + "must set a valid key in YOUTUBE_API_KEY."),
    API_KEY_RESTRICTED("The server's YouTube API key is not allowed to make this request because of its API or "
            + "application restrictions. The server administrator must allow YouTube Data API v3 for this key "
            + "and this server."),
    API_NOT_ENABLED("YouTube Data API v3 is not enabled for the server's Google Cloud project. The server "
            + "administrator must enable it."),
    AUTHENTICATION_FAILED("YouTube rejected the server's credentials as missing, invalid or expired. The server "
            + "administrator must reconfigure them."),
    ACCESS_DENIED("YouTube denied access to this request."),
    BAD_REQUEST("YouTube rejected the request as invalid."),
    UPSTREAM_UNAVAILABLE("YouTube is temporarily unavailable. Try again later."),
    NETWORK_ERROR("Could not reach YouTube (network error or timeout)."),
    INVALID_RESPONSE("YouTube returned a response that could not be understood."),
    API_ERROR("YouTube returned an unexpected error."),

    INVALID_MAX_RESULTS("maxResults must be a whole number from 1 to 50."),
    RESPONSE_TIMEOUT("Finding similar videos took too long. Try again in a moment."),
    INTERNAL_ERROR("Something went wrong while finding similar videos. Try again later.");

    private final String message;

    ErrorCode(String message) {
        this.message = message;
    }

    public String message() {
        return message;
    }
}
