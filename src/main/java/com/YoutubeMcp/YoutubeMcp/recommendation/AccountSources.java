package com.YoutubeMcp.YoutubeMcp.recommendation;

import java.util.ArrayList;
import java.util.List;

/** An ephemeral snapshot for the current principal, not a recommendation result. */
public record AccountSources(SourceData<VideoMetadata> likedVideos,
                             SourceData<ChannelMetadata> subscriptions,
                             SourceData<VideoMetadata> playlistVideos) {
    public List<String> disclosures() {
        var messages = new ArrayList<String>();
        disclose(messages, "Liked videos", likedVideos.status());
        disclose(messages, "Subscriptions", subscriptions.status());
        disclose(messages, "Playlist videos", playlistVideos.status());
        messages.add("These sources contain account metadata, not watch history or viewing duration.");
        messages.add("Missing metadata, including duration, language and tags, is returned as unknown.");
        return List.copyOf(messages);
    }

    private static void disclose(List<String> messages, String name, SourceData.Status status) {
        switch (status) {
            case EMPTY -> messages.add(name + ": no items were returned.");
            case INACCESSIBLE -> messages.add(name + ": the source could not be accessed.");
            case PARTIAL -> messages.add(name + ": coverage is partial because of retrieval limits or unavailable items.");
            case AVAILABLE -> { }
        }
    }
}
