package com.YoutubeMcp.YoutubeMcp.recommendation;

import java.util.List;
import java.util.Objects;

/** Keeps missing sources distinct from empty sources for FR-07/FR-08 disclosures. */
public record SourceData<T>(Status status, List<T> items) {
    public enum Status {
        AVAILABLE, EMPTY, INACCESSIBLE, PARTIAL
    }

    public SourceData {
        Objects.requireNonNull(status, "status");
        items = List.copyOf(items);
        if ((status == Status.EMPTY || status == Status.INACCESSIBLE) && !items.isEmpty()) {
            throw new IllegalArgumentException("Empty or inaccessible sources cannot contain items");
        }
        if (status == Status.AVAILABLE && items.isEmpty()) {
            throw new IllegalArgumentException("Use EMPTY for a successfully retrieved empty source");
        }
    }
}
