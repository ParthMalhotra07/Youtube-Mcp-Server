package com.YoutubeMcp.YoutubeMcp.similarvideo;

/** Thrown when a video URL or ID fails validation. The message never echoes the raw input. */
public class InvalidVideoIdException extends RuntimeException {

    private final ErrorCode errorCode;

    public InvalidVideoIdException(ErrorCode errorCode) {
        super(errorCode.message());
        this.errorCode = errorCode;
    }

    public ErrorCode errorCode() {
        return errorCode;
    }
}
