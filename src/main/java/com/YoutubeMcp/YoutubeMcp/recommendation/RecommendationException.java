package com.YoutubeMcp.YoutubeMcp.recommendation;

/** Safe errors: never attach upstream response bodies, credentials, or causes. */
public final class RecommendationException extends RuntimeException {
    public enum Code {
        AUTH_REQUIRED, WRITE_CONSENT_REQUIRED, NO_YOUTUBE_CHANNEL, QUOTA_EXCEEDED, QUOTA_STATE_UNAVAILABLE,
        RATE_LIMITED, SOURCE_INACCESSIBLE, NETWORK_ERROR, UPSTREAM_UNAVAILABLE, INVALID_RESPONSE, API_ERROR, NO_SEARCH_TERMS
    }

    private final Code code;

    public RecommendationException(Code code) {
        super(switch (code) {
            case AUTH_REQUIRED -> "Connect or reconnect Google with YouTube consent.";
            case WRITE_CONSENT_REQUIRED -> "Reconnect Google with YouTube playlist write consent.";
            case NO_YOUTUBE_CHANNEL -> "This Google account needs a YouTube channel.";
            case QUOTA_EXCEEDED -> "The estimated daily YouTube quota budget is exhausted.";
            case QUOTA_STATE_UNAVAILABLE -> "Quota accounting is unavailable; no YouTube request was allowed.";
            case RATE_LIMITED -> "YouTube rate-limited this request. Try again later.";
            case SOURCE_INACCESSIBLE -> "This account source is unavailable or inaccessible.";
            case NETWORK_ERROR -> "Could not reach YouTube. Try again later.";
            case UPSTREAM_UNAVAILABLE -> "YouTube is temporarily unavailable. Try again later.";
            case INVALID_RESPONSE -> "YouTube returned incomplete or invalid response data.";
            case API_ERROR -> "YouTube rejected the request.";
            case NO_SEARCH_TERMS -> "Add a topic because the available account metadata has no searchable text.";
        });
        this.code = code;
    }

    public Code code() {
        return code;
    }
}
