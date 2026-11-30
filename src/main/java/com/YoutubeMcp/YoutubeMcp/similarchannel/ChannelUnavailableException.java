package com.YoutubeMcp.YoutubeMcp.similarchannel;

/** Thrown when the channel is not found or is unavailable through the YouTube API. */
public class ChannelUnavailableException extends RuntimeException {
    public ChannelUnavailableException() {
        super(ChannelErrorCode.CHANNEL_UNAVAILABLE.message());
    }
}

