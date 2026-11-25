package com.YoutubeMcp.YoutubeMcp.recommendation;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** Deterministic local metadata ranking; it does not call or imitate YouTube's feed algorithm. */
public final class RecommendationRanker {
    private static final Pattern TOKEN = Pattern.compile("[\\p{L}\\p{N}]{2,}");

    public List<VideoRecommendation> rank(InterestProfile profile, AccountSources account,
                                          List<VideoMetadata> candidates, int limit) {
        if (limit < 1 || limit > 50) throw new IllegalArgumentException("limit must be between 1 and 50");
        var knownVideoIds = new HashSet<String>();
        account.likedVideos().items().forEach(video -> knownVideoIds.add(video.videoId()));
        account.playlistVideos().items().forEach(video -> knownVideoIds.add(video.videoId()));

        var unique = new LinkedHashSet<String>();
        var scored = new ArrayList<Scored>();
        for (var candidate : candidates) {
            if (knownVideoIds.contains(candidate.videoId()) || !unique.add(candidate.videoId())) continue;
            var item = score(profile, candidate);
            if (!item.signals().isEmpty()) scored.add(item);
        }
        scored.sort((left, right) -> {
            int scoreOrder = Double.compare(right.score(), left.score());
            return scoreOrder != 0 ? scoreOrder : left.video().videoId().compareTo(right.video().videoId());
        });
        return scored.stream().limit(limit).map(item -> new VideoRecommendation(item.video().videoId(),
                item.video().title(), item.video().channelTitle(), item.video().url(), item.score(), item.signals())).toList();
    }

    private Scored score(InterestProfile profile, VideoMetadata video) {
        var candidateTerms = new HashMap<String, Double>();
        addTokens(video.title(), 2.0, candidateTerms);
        addTokens(video.description(), 1.0, candidateTerms);
        if (video.tags() != null) video.tags().forEach(tag -> addTokens(tag, 2.0, candidateTerms));

        double dot = 0;
        double profileNorm = 0;
        double candidateNorm = 0;
        for (double value : profile.terms().values()) profileNorm += value * value;
        for (double value : candidateTerms.values()) candidateNorm += value * value;
        var signals = new ArrayList<String>();
        for (var entry : profile.terms().entrySet()) {
            var candidateWeight = candidateTerms.get(entry.getKey());
            if (candidateWeight != null) {
                dot += entry.getValue() * candidateWeight;
                signals.add("term:" + entry.getKey());
            }
        }
        double lexical = profileNorm == 0 || candidateNorm == 0 ? 0 : dot / Math.sqrt(profileNorm * candidateNorm);

        double categoryScore = 0;
        if (video.categoryId() != null && profile.categories().containsKey(video.categoryId())) {
            categoryScore = 1;
            signals.add("category:" + video.categoryId());
        }
        double channelScore = 0;
        if (video.channelId() != null && profile.channels().containsKey(video.channelId())) {
            channelScore = 1;
            signals.add("channel:" + video.channelId());
        }

        double score = 0;
        double totalWeight = 0;
        if (!profile.terms().isEmpty()) { score += lexical * 0.70; totalWeight += 0.70; }
        if (!profile.categories().isEmpty()) { score += categoryScore * 0.15; totalWeight += 0.15; }
        if (!profile.channels().isEmpty()) { score += channelScore * 0.15; totalWeight += 0.15; }
        return new Scored(video, totalWeight == 0 ? 0 : score / totalWeight, List.copyOf(signals));
    }

    private static void addTokens(String text, double weight, Map<String, Double> result) {
        if (text == null || text.isBlank()) return;
        var matcher = TOKEN.matcher(Normalizer.normalize(text, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT));
        while (matcher.find()) result.merge(matcher.group(), weight, Double::sum);
    }

    private record Scored(VideoMetadata video, double score, List<String> signals) { }
}
