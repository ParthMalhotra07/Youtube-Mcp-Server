package com.YoutubeMcp.YoutubeMcp.similarvideo;

/**
 * A failure talking to the YouTube Data API. The message is always the fixed text of the
 * {@link ErrorCode}: never the raw response, request URL or key.
 */
public class YouTubeApiException extends RuntimeException {

    private final ErrorCode errorCode;

    public YouTubeApiException(ErrorCode errorCode) {
        this(errorCode, null);
    }

    public YouTubeApiException(ErrorCode errorCode, Throwable cause) {
        super(errorCode.message(), cause);
        this.errorCode = errorCode;
    }

    public ErrorCode errorCode() {
        return errorCode;
    }
}
