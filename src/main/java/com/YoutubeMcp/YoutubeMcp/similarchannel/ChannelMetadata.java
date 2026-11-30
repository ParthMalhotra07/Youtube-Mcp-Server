package com.YoutubeMcp.YoutubeMcp.similarchannel;

import java.util.List;

/**
 * Public metadata of one YouTube channel, as needed for similarity scoring (FR-2).
 * Null fields mean the data is unavailable; they are not treated as empty (BR-03).
 */
public record ChannelMetadata(
        String id,
        String title,
        String description,
        List<String> topicCategories,
        String country,
        String defaultLanguage,
        Long subscriberCount,
        Long videoCount) {

    /** Canonical watch URL for this channel. */
    public String url() {
        return "https://www.youtube.com/channel/" + id;
    }
}

