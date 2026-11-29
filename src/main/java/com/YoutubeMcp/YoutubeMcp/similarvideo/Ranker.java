package com.YoutubeMcp.YoutubeMcp.similarvideo;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;

/**
 * Orders scored candidates from most to least similar and keeps the top ones. Ties are broken by
 * newest first, then by video id, so the same input always gives the same order.
 *
 * <p>Candidates below the minimum score are dropped: a list of "similar" videos should not be
 * padded with ones that share nothing meaningful. A score that is not a finite number is never
 * ranked (NaN would otherwise sort to the top).
 */
public final class Ranker {

    /** Most results one request can return (SRS: maxResults 1 to 50). */
    public static final int MAX_RESULTS = 50;
    /** Results returned when the caller does not say how many. */
    public static final int DEFAULT_RESULTS = 10;

    static final Comparator<ScoredVideo> ORDER = Comparator
            .comparingDouble(ScoredVideo::score).reversed()
            .thenComparing(s -> s.video().publishedAt(), Comparator.nullsLast(Comparator.<Instant>reverseOrder()))
            .thenComparing(s -> s.video().id(), Comparator.nullsLast(Comparator.<String>naturalOrder()));

    private Ranker() {
    }

    /** Ranks without a minimum score. */
    public static List<ScoredVideo> rank(List<ScoredVideo> scored, int limit) {
        return rank(scored, limit, 0.0);
    }

    /**
     * @param limit how many results to keep; values outside 1 to {@value #MAX_RESULTS} are clamped,
     *              so a caller can never ask for an unbounded list
     * @param minimumScore candidates scoring below this are left out
     */
    public static List<ScoredVideo> rank(List<ScoredVideo> scored, int limit, double minimumScore) {
        int bounded = Math.max(1, Math.min(limit, MAX_RESULTS));
        return scored.stream()
                .filter(s -> s != null && s.video() != null)
                .filter(s -> Double.isFinite(s.score()) && s.score() >= minimumScore)
                .sorted(ORDER)
                .limit(bounded)
                .toList();
    }
}
