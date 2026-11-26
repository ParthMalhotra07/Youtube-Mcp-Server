package com.YoutubeMcp.YoutubeMcp.similarvideo;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;

/**
 * Orders scored candidates from most to least similar and keeps the top ones. Ties are broken by
 * newest first, then by video id, so the same input always gives the same order.
 */
public final class Ranker {

    /** Most results one request can return (SRS: maxResults 1 to 50). */
    public static final int MAX_RESULTS = 50;
    /** Results returned when the caller does not say how many. */
    public static final int DEFAULT_RESULTS = 10;

    static final Comparator<ScoredVideo> ORDER = Comparator
            .comparingDouble(ScoredVideo::score).reversed()
            .thenComparing(s -> s.video().publishedAt(), Comparator.nullsLast(Comparator.<Instant>reverseOrder()))
            .thenComparing(s -> s.video().id());

    private Ranker() {
    }

    /**
     * @param limit how many results to keep; values outside 1 to {@value #MAX_RESULTS} are clamped,
     *              so a caller can never ask for an unbounded list
     */
    public static List<ScoredVideo> rank(List<ScoredVideo> scored, int limit) {
        int bounded = Math.max(1, Math.min(limit, MAX_RESULTS));
        return scored.stream().sorted(ORDER).limit(bounded).toList();
    }
}
