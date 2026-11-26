package com.YoutubeMcp.YoutubeMcp.similarvideo;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Scores how similar each candidate is to the source video, from metadata only (the YouTube API
 * offers no related-videos endpoint). The score is a weighted sum of five signals:
 * TF-IDF cosine of the text, tag overlap, same category, same channel and closeness in length.
 *
 * <p>Inputs are bounded so one request cannot make scoring expensive: at most
 * {@value #MAX_SCORED_CANDIDATES} candidates are scored (the rest are ignored) and at most
 * {@value #MAX_TAGS_PER_VIDEO} tags per video are compared. Text length is already bounded by
 * {@link TextNormalizer} and {@link MetadataSanitizer}.
 */
public final class SimilarityScorer {

    static final int MAX_SCORED_CANDIDATES = 200;
    static final int MAX_TAGS_PER_VIDEO = 50;

    private final ScoringWeights weights;

    public SimilarityScorer(ScoringWeights weights) {
        this.weights = Objects.requireNonNull(weights, "weights");
    }

    public ScoringWeights weights() {
        return weights;
    }

    /** Scores every candidate. TF-IDF is fitted on the source plus all candidates together. */
    public List<ScoredVideo> score(VideoMetadata source, List<VideoMetadata> allCandidates) {
        List<VideoMetadata> candidates = allCandidates.size() > MAX_SCORED_CANDIDATES
                ? allCandidates.subList(0, MAX_SCORED_CANDIDATES)
                : allCandidates;
        List<Map<String, Double>> corpus = new ArrayList<>();
        corpus.add(DocumentTerms.weightedTerms(source));
        for (VideoMetadata candidate : candidates) {
            corpus.add(DocumentTerms.weightedTerms(candidate));
        }
        TfIdfVectorizer vectorizer = TfIdfVectorizer.fit(corpus);
        Map<String, Double> sourceVector = vectorizer.vectorize(corpus.get(0));
        Set<String> sourceTags = normalizedTags(source);

        List<ScoredVideo> scored = new ArrayList<>(candidates.size());
        for (int i = 0; i < candidates.size(); i++) {
            VideoMetadata candidate = candidates.get(i);
            SimilaritySignals signals = new SimilaritySignals(
                    CosineSimilarity.between(sourceVector, vectorizer.vectorize(corpus.get(i + 1))),
                    jaccard(sourceTags, normalizedTags(candidate)),
                    same(source.categoryId(), candidate.categoryId()),
                    same(source.channelId(), candidate.channelId()),
                    durationCloseness(source.duration(), candidate.duration()));
            scored.add(new ScoredVideo(candidate, combine(signals), signals));
        }
        return scored;
    }

    private double combine(SimilaritySignals s) {
        return weights.text() * s.text()
                + weights.tags() * s.tags()
                + weights.category() * s.category()
                + weights.channel() * s.channel()
                + weights.duration() * s.duration();
    }

    /** Tags compared whole, ignoring case and surrounding spaces. */
    private static Set<String> normalizedTags(VideoMetadata video) {
        Set<String> tags = new HashSet<>();
        for (String tag : video.tags()) {
            if (tags.size() == MAX_TAGS_PER_VIDEO) {
                break;
            }
            tags.add(tag.trim().toLowerCase(Locale.ROOT));
        }
        return tags;
    }

    /** Shared tags divided by all distinct tags of both videos. */
    static double jaccard(Set<String> a, Set<String> b) {
        Set<String> union = new HashSet<>(a);
        union.addAll(b);
        Set<String> shared = new HashSet<>(a);
        shared.retainAll(b);
        return (double) shared.size() / union.size();
    }

    private static double same(String a, String b) {
        return a != null && a.equals(b) ? 1.0 : 0.0;
    }

    /** Shorter length divided by longer length: 1 for equal lengths, near 0 for very different ones. */
    static double durationCloseness(Duration a, Duration b) {
        long x = a.toSeconds();
        long y = b.toSeconds();
        long longer = Math.max(x, y);
        return longer == 0 ? 1.0 : (double) Math.min(x, y) / longer;
    }
}
