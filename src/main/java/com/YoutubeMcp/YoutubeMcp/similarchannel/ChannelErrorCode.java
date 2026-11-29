package com.YoutubeMcp.YoutubeMcp.similarchannel;

/** Machine-readable error codes for similar-channel discovery (FR-2). */
public enum ChannelErrorCode {
    EMPTY_INPUT("No channel URL, handle, or ID was provided."),
    INPUT_TOO_LONG("The channel input is too long."),
    UNSUPPORTED_URL("This URL cannot be resolved through the official YouTube Data API. "
            + "Please supply a @handle (or https://www.youtube.com/@handle URL) or a canonical "
            + "https://www.youtube.com/channel/UC... URL."),
    INVALID_CHANNEL_ID("A YouTube channel ID must start with 'UC' and be 24 characters long "
            + "(or provide a @handle or canonical channel URL)."),
    INVALID_HANDLE("A YouTube handle must start with '@' and be 2 to 64 characters long "
            + "(letters, digits, combining marks, '.', '_', '·' or '-')."),

    CHANNEL_UNAVAILABLE("The channel is not found or unavailable."),
    QUOTA_EXCEEDED("The YouTube API daily quota is used up. Try again after it resets."),
    QUOTA_BUDGET_EXCEEDED("This request would exceed the server's daily YouTube API quota budget. Try again after it resets."),
    RATE_LIMITED("YouTube is rate limiting requests. Try again shortly."),
    API_KEY_INVALID("The server's YouTube API key was rejected as invalid or expired. The server administrator "
            + "must set a valid key in YOUTUBE_API_KEY."),
    API_KEY_RESTRICTED("The server's YouTube API key is not allowed to make this request because of its API or "
            + "application restrictions."),
    API_NOT_ENABLED("YouTube Data API v3 is not enabled for the server's Google Cloud project."),
    AUTHENTICATION_FAILED("YouTube rejected the server's credentials."),
    ACCESS_DENIED("YouTube denied access to this request."),
    BAD_REQUEST("YouTube rejected the request as invalid."),
    UPSTREAM_UNAVAILABLE("YouTube is temporarily unavailable. Try again later."),
    NETWORK_ERROR("Could not reach YouTube (network error or timeout)."),
    INVALID_RESPONSE("YouTube returned a response that could not be understood."),
    API_ERROR("YouTube returned an unexpected error."),

    INVALID_MAX_RESULTS("maxResults must be a whole number from 1 to 50."),
    RESPONSE_TIMEOUT("Finding similar channels took too long. Try again in a moment."),
    INTERNAL_ERROR("Something went wrong while finding similar channels. Try again later.");

    private final String message;

    ChannelErrorCode(String message) {
        this.message = message;
    }

    public String message() {
        return message;
    }
}

