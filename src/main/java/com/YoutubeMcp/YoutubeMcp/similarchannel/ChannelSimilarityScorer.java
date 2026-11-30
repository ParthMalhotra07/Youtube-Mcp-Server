package com.YoutubeMcp.YoutubeMcp.similarchannel;

import com.YoutubeMcp.YoutubeMcp.similarvideo.CosineSimilarity;
import com.YoutubeMcp.YoutubeMcp.similarvideo.TextNormalizer;
import com.YoutubeMcp.YoutubeMcp.similarvideo.TfIdfVectorizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Scores how similar each candidate channel is to the seed channel, from metadata only (FR-2).
 *
 * <p>Signals used:
 * <ol>
 *   <li>TF-IDF cosine similarity of title (2×) + description + topic names (when either channel has text)
 *   <li>Topic category overlap (Jaccard over distinct normalized topics; omitted if either lacks topics)
 *   <li>Same country (omitted if either lacks country)
 *   <li>Same default language (omitted if either lacks defaultLanguage)
 * </ol>
 *
 * <p>Missing metadata is never treated as a match or mismatch (BR-03): omitted signals do not
 * penalize a channel, and remaining weights are renormalized.
 */
public final class ChannelSimilarityScorer {

    static final int MAX_SCORED_CANDIDATES = 200;

    private static final double W_TEXT = 0.55;
    private static final double W_TOPIC = 0.25;
    private static final double W_COUNTRY = 0.10;
    private static final double W_LANG = 0.10;

    static final Comparator<ScoredChannel> ORDER = Comparator
            .comparingDouble(ScoredChannel::score).reversed()
            .thenComparing(s -> s.channel().id(), Comparator.nullsLast(String::compareTo));

    private ChannelSimilarityScorer() {
    }

    /**
     * Scores every unique non-seed candidate against the seed.
     */
    public static List<ScoredChannel> score(ChannelMetadata seed, List<ChannelMetadata> allCandidates) {
        Map<String, ChannelMetadata> unique = new LinkedHashMap<>();
        for (ChannelMetadata c : allCandidates) {
            if (unique.size() == MAX_SCORED_CANDIDATES) {
                break;
            }
            if (c != null && c.id() != null && !Objects.equals(c.id(), seed.id())) {
                unique.putIfAbsent(c.id(), c);
            }
        }
        List<ChannelMetadata> candidates = List.copyOf(unique.values());
        if (candidates.isEmpty()) {
            return List.of();
        }

        List<Map<String, Double>> corpus = new ArrayList<>(candidates.size() + 1);
        corpus.add(channelTerms(seed));
        for (ChannelMetadata c : candidates) {
            corpus.add(channelTerms(c));
        }
        TfIdfVectorizer vectorizer = TfIdfVectorizer.fit(corpus);
        Map<String, Double> seedVector = vectorizer.vectorize(corpus.get(0));
        Set<String> seedTopics = normalizedTopics(seed.topicCategories());

        List<ScoredChannel> scored = new ArrayList<>(candidates.size());
        for (int i = 0; i < candidates.size(); i++) {
            ChannelMetadata candidate = candidates.get(i);
            scored.add(computeScore(seed, seedVector, seedTopics,
                    vectorizer.vectorize(corpus.get(i + 1)), candidate));
        }
        return scored;
    }

    private static ScoredChannel computeScore(ChannelMetadata seed, Map<String, Double> seedVector,
                                              Set<String> seedTopics, Map<String, Double> candidateVector,
                                              ChannelMetadata candidate) {
        double totalWeight = 0.0;
        double weightedSum = 0.0;

        if (!seedVector.isEmpty() || !candidateVector.isEmpty()) {
            double textSim = CosineSimilarity.between(seedVector, candidateVector);
            weightedSum += W_TEXT * textSim;
            totalWeight += W_TEXT;
        }

        Set<String> candTopics = normalizedTopics(candidate.topicCategories());
        if (!seedTopics.isEmpty() && !candTopics.isEmpty()) {
            long intersection = seedTopics.stream().filter(candTopics::contains).count();
            Set<String> union = new HashSet<>(seedTopics);
            union.addAll(candTopics);
            double jaccard = union.isEmpty() ? 0.0 : (double) intersection / union.size();
            weightedSum += W_TOPIC * jaccard;
            totalWeight += W_TOPIC;
        }

        if (seed.country() != null && candidate.country() != null) {
            double match = seed.country().equalsIgnoreCase(candidate.country()) ? 1.0 : 0.0;
            weightedSum += W_COUNTRY * match;
            totalWeight += W_COUNTRY;
        }

        if (seed.defaultLanguage() != null && candidate.defaultLanguage() != null) {
            double match = seed.defaultLanguage().equalsIgnoreCase(candidate.defaultLanguage()) ? 1.0 : 0.0;
            weightedSum += W_LANG * match;
            totalWeight += W_LANG;
        }

        double score = totalWeight == 0.0 ? 0.0 : Math.max(0.0, Math.min(1.0, weightedSum / totalWeight));
        double coverage = Math.max(0.0, Math.min(1.0, totalWeight));
        return new ScoredChannel(candidate, score, coverage);
    }

    private static Map<String, Double> channelTerms(ChannelMetadata channel) {
        Map<String, Double> terms = new LinkedHashMap<>();
        addTokens(terms, channel.title(), 2.0);
        addTokens(terms, channel.description(), 1.0);
        if (channel.topicCategories() != null) {
            for (String topic : channel.topicCategories()) {
                addTokens(terms, topicLabel(topic), 1.5);
            }
        }
        return terms;
    }

    private static void addTokens(Map<String, Double> terms, String text, double weight) {
        for (String token : TextNormalizer.tokenize(text)) {
            terms.merge(token, weight, Double::sum);
        }
    }

    private static Set<String> normalizedTopics(List<String> topics) {
        if (topics == null || topics.isEmpty()) {
            return Set.of();
        }
        Set<String> normalized = new HashSet<>();
        for (String topic : topics) {
            if (topic != null && !topic.isBlank()) {
                normalized.add(topicLabel(topic).toLowerCase(Locale.ROOT));
            }
        }
        return Set.copyOf(normalized);
    }

    /** Extracts the human-readable leaf segment from a Wikipedia topic URL (or returns the string). */
    static String topicLabel(String topic) {
        if (topic == null) return "";
        String trimmed = topic.strip();
        int slash = trimmed.lastIndexOf('/');
        String leaf = (slash >= 0 && slash < trimmed.length() - 1) ? trimmed.substring(slash + 1) : trimmed;
        return leaf.replace('_', ' ');
    }

    /** Ranks scored channels by descending score and breaks ties deterministically by channel ID. */
    public static List<ScoredChannel> rank(List<ScoredChannel> scored, int limit) {
        int bounded = Math.max(1, Math.min(limit, 50));
        return scored.stream()
                .filter(s -> s != null && s.channel() != null)
                .filter(s -> Double.isFinite(s.score()))
                .sorted(ORDER)
                .limit(bounded)
                .toList();
    }
}
