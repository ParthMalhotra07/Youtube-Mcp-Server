package com.YoutubeMcp.YoutubeMcp.similarchannel;

/** Thrown when a YouTube API call for channels fails. */
public class ChannelApiException extends RuntimeException {

    private final ChannelErrorCode code;

    public ChannelApiException(ChannelErrorCode code) {
        super(code.message());
        this.code = code;
    }

    public ChannelApiException(ChannelErrorCode code, Throwable cause) {
        super(code.message(), cause);
        this.code = code;
    }

    public ChannelErrorCode code() {
        return code;
    }
}

