package com.YoutubeMcp.YoutubeMcp.similarchannel;

/** Thrown when a channel input cannot be parsed into a resolvable form. */
public class ChannelInputException extends RuntimeException {

    private final ChannelErrorCode code;

    public ChannelInputException(ChannelErrorCode code) {
        super(code.message());
        this.code = code;
    }

    public ChannelErrorCode code() {
        return code;
    }
}

