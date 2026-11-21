package com.YoutubeMcp.YoutubeMcp.recommendation;

import java.util.Objects;

public record ChannelMetadata(String channelId, String title, String description) {
    public ChannelMetadata {
        Objects.requireNonNull(channelId, "channelId");
        if (channelId.isBlank()) {
            throw new IllegalArgumentException("channelId must not be blank");
        }
    }
}
