package com.YoutubeMcp.YoutubeMcp.similarvideo;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Scores how similar each candidate is to the source video, from metadata only (the YouTube API
 * offers no related-videos endpoint). The score is a weighted average of six signals:
 * TF-IDF cosine of the text, tag overlap, same category, same channel, closeness in length and how
 * recently the candidate was published. Recency is measured against an injectable {@link Clock}, so
 * tests are repeatable.
 *
 * <p><b>Unknown is not a match or a mismatch (BR-05).</b> A signal that cannot be computed because
 * a video lacks the data (no tags, no category, unknown length, unknown publish date) is left out, and the remaining
 * weights are renormalised so they still add up to 1. The text signal is always known.
 *
 * <p>Inputs are bounded so one request cannot make scoring expensive: at most
 * {@value #MAX_SCORED_CANDIDATES} candidates are scored (the rest are ignored) and at most
 * {@value #MAX_TAGS_PER_VIDEO} tags per video are compared. Text length is already bounded by
 * {@link TextNormalizer} and {@link MetadataSanitizer}.
 */
public final class SimilarityScorer {

    static final int MAX_SCORED_CANDIDATES = 200;
    static final int MAX_TAGS_PER_VIDEO = 50;

    /** Age at which the recency signal has dropped to one half. */
    static final Duration RECENCY_HALF_LIFE = Duration.ofDays(365);

    private final ScoringWeights weights;
    private final Clock clock;

    public SimilarityScorer(ScoringWeights weights) {
        this(weights, Clock.systemUTC());
    }

    public SimilarityScorer(ScoringWeights weights, Clock clock) {
        this.weights = Objects.requireNonNull(weights, "weights");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public ScoringWeights weights() {
        return weights;
    }

    /**
     * Scores every candidate. TF-IDF is fitted on the source plus all candidates together. A
     * candidate with the same id as the source is skipped: a video is not similar to itself.
     */
    public List<ScoredVideo> score(VideoMetadata source, List<VideoMetadata> allCandidates) {
        List<VideoMetadata> candidates = new ArrayList<>();
        for (VideoMetadata candidate : allCandidates) {
            if (candidates.size() == MAX_SCORED_CANDIDATES) {
                break;
            }
            if (candidate != null && !Objects.equals(candidate.id(), source.id())) {
                candidates.add(candidate);
            }
        }

        List<Map<String, Double>> corpus = new ArrayList<>();
        corpus.add(DocumentTerms.weightedTerms(source));
        for (VideoMetadata candidate : candidates) {
            corpus.add(DocumentTerms.weightedTerms(candidate));
        }
        TfIdfVectorizer vectorizer = TfIdfVectorizer.fit(corpus);
        Map<String, Double> sourceVector = vectorizer.vectorize(corpus.get(0));
        Set<String> sourceTags = normalizedTags(source);
        Instant now = clock.instant();

        List<ScoredVideo> scored = new ArrayList<>(candidates.size());
        for (int i = 0; i < candidates.size(); i++) {
            VideoMetadata candidate = candidates.get(i);
            Set<String> candidateTags = normalizedTags(candidate);
            SimilaritySignals signals = new SimilaritySignals(
                    CosineSimilarity.between(sourceVector, vectorizer.vectorize(corpus.get(i + 1))),
                    sourceTags.isEmpty() || candidateTags.isEmpty() ? null : jaccard(sourceTags, candidateTags),
                    same(source.categoryId(), candidate.categoryId()),
                    same(source.channelId(), candidate.channelId()),
                    durationCloseness(source.duration(), candidate.duration()),
                    recency(candidate.publishedAt(), now));
            scored.add(combine(candidate, signals));
        }
        return scored;
    }

    /** Weighted average over the known signals only. */
    private ScoredVideo combine(VideoMetadata candidate, SimilaritySignals s) {
        double[] sum = {0.0, 0.0};
        add(sum, s.text(), weights.text());
        add(sum, s.tags(), weights.tags());
        add(sum, s.category(), weights.category());
        add(sum, s.channel(), weights.channel());
        add(sum, s.duration(), weights.duration());
        add(sum, s.recency(), weights.recency());

        double usedWeight = sum[1];
        double score = usedWeight > 0.0 ? sum[0] / usedWeight : 0.0;
        if (!Double.isFinite(score)) {
            score = 0.0;
        }
        score = Math.max(0.0, Math.min(1.0, score));
        double coverage = Math.max(0.0, Math.min(1.0, usedWeight));
        return new ScoredVideo(candidate, score, s, coverage);
    }

    private static void add(double[] sum, Double signal, double weight) {
        if (signal != null && Double.isFinite(signal)) {
            sum[0] += weight * signal;
            sum[1] += weight;
        }
    }

    /** Tags compared whole, ignoring case and surrounding spaces. Blank and missing tags are ignored. */
    private static Set<String> normalizedTags(VideoMetadata video) {
        Set<String> tags = new HashSet<>();
        if (video.tags() == null) {
            return tags;
        }
        for (String tag : video.tags()) {
            if (tags.size() == MAX_TAGS_PER_VIDEO) {
                break;
            }
            if (tag != null && !tag.isBlank()) {
                tags.add(tag.trim().toLowerCase(Locale.ROOT));
            }
        }
        return tags;
    }

    /** Shared tags divided by all distinct tags of both videos; 0 when there are no tags at all. */
    static double jaccard(Set<String> a, Set<String> b) {
        Set<String> union = new HashSet<>(a);
        union.addAll(b);
        if (union.isEmpty()) {
            return 0.0;
        }
        Set<String> shared = new HashSet<>(a);
        shared.retainAll(b);
        return (double) shared.size() / union.size();
    }

    /** 1 if equal, 0 if different, null (unknown) if either side is missing or blank. */
    private static Double same(String a, String b) {
        if (a == null || b == null || a.isBlank() || b.isBlank()) {
            return null;
        }
        return a.equals(b) ? 1.0 : 0.0;
    }

    /**
     * Shorter length divided by longer length: 1 for equal lengths, near 0 for very different ones.
     * Unknown (null) if either length is missing or zero: live streams report zero, which is not a
     * real length (BR-05).
     */
    static Double durationCloseness(Duration a, Duration b) {
        if (a == null || b == null || a.isZero() || b.isZero() || a.isNegative() || b.isNegative()) {
            return null;
        }
        long x = a.toSeconds();
        long y = b.toSeconds();
        long longer = Math.max(x, y);
        return longer == 0 ? null : (double) Math.min(x, y) / longer;
    }

    /**
     * 1 for a video published now (or, through clock skew, in the future), halving every
     * {@link #RECENCY_HALF_LIFE}. Unknown (null) when the publish date is missing (BR-05).
     */
    static Double recency(Instant publishedAt, Instant now) {
        if (publishedAt == null || now == null) {
            return null;
        }
        if (!publishedAt.isBefore(now)) {
            return 1.0;
        }
        double ageDays = Duration.between(publishedAt, now).toSeconds() / 86_400.0;
        return Math.pow(0.5, ageDays / RECENCY_HALF_LIFE.toDays());
    }
}
