package com.YoutubeMcp.YoutubeMcp.similarvideo;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;

/**
 * Orders scored candidates from most to least similar and keeps the top ones. Ties are broken by
 * newest first, then by video id, so the same input always gives the same order.
 */
public final class Ranker {

    static final Comparator<ScoredVideo> ORDER = Comparator
            .comparingDouble(ScoredVideo::score).reversed()
            .thenComparing(s -> s.video().publishedAt(), Comparator.nullsLast(Comparator.<Instant>reverseOrder()))
            .thenComparing(s -> s.video().id());

    private Ranker() {
    }

    public static List<ScoredVideo> rank(List<ScoredVideo> scored, int limit) {
        return scored.stream().sorted(ORDER).limit(limit).toList();
    }
}
