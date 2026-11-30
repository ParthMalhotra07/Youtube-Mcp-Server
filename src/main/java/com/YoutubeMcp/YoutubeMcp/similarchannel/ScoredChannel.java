package com.YoutubeMcp.YoutubeMcp.similarchannel;

/** A channel, its similarity score in [0, 1], and the signal coverage in [0, 1]. */
public record ScoredChannel(ChannelMetadata channel, double score, double coverage) {

    public ScoredChannel(ChannelMetadata channel, double score) {
        this(channel, score, 1.0);
    }
}
