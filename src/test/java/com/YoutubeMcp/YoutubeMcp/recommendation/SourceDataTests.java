package com.YoutubeMcp.YoutubeMcp.recommendation;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SourceDataTests {
    @Test
    void distinguishesEmptyInaccessibleAndPartialSources() {
        var empty = new SourceData<>(SourceData.Status.EMPTY, List.of());
        var inaccessible = new SourceData<>(SourceData.Status.INACCESSIBLE, List.of());
        var partial = new SourceData<>(SourceData.Status.PARTIAL, List.of("retrieved item"));
        assertNotEquals(empty.status(), inaccessible.status());
        assertEquals(List.of("retrieved item"), partial.items());
        assertThrows(IllegalArgumentException.class,
                () -> new SourceData<>(SourceData.Status.EMPTY, List.of("item")));
        assertThrows(IllegalArgumentException.class,
                () -> new SourceData<>(SourceData.Status.INACCESSIBLE, List.of("item")));
        assertThrows(IllegalArgumentException.class,
                () -> new SourceData<>(SourceData.Status.AVAILABLE, List.of()));
    }

    @Test
    void sourceDataCannotChangeAfterCollection() {
        var input = new ArrayList<>(List.of("first"));
        var source = new SourceData<>(SourceData.Status.AVAILABLE, input);
        input.add("second");
        assertEquals(List.of("first"), source.items());
        assertThrows(UnsupportedOperationException.class, () -> source.items().add("third"));
    }

    @Test
    void preservesUnknownVideoMetadata() {
        var video = new VideoMetadata("example1234", null, null, null, null, null, null, null, null);
        assertNull(video.durationSeconds());
        assertNull(video.language());
        assertNull(video.tags());
        assertEquals("https://www.youtube.com/watch?v=example1234", video.url());
    }

    @Test
    void rejectsInvalidMetadataAndMissingSourceState() {
        assertThrows(IllegalArgumentException.class,
                () -> new VideoMetadata(" ", null, null, null, null, null, null, null, null));
        assertThrows(IllegalArgumentException.class,
                () -> new VideoMetadata("example1234", null, null, null, null, null, null, -1L, null));
        assertThrows(IllegalArgumentException.class, () -> new ChannelMetadata("", null, null));
        assertThrows(NullPointerException.class, () -> new SourceData<>(null, List.of()));
    }
}
