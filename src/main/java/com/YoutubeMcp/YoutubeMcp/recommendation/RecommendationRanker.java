package com.YoutubeMcp.YoutubeMcp.recommendation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Deterministic local metadata ranking; it does not call or imitate YouTube's feed algorithm. */
public final class RecommendationRanker {

    public List<VideoRecommendation> rank(InterestProfile profile, AccountSources account,
                                          List<VideoMetadata> candidates, int limit) {
        return rank(profile, account, candidates, limit, Set.of());
    }

    public List<VideoRecommendation> rank(InterestProfile profile, AccountSources account,
                                          List<VideoMetadata> candidates, int limit,
                                          Set<String> excludedVideoIds) {
        if (limit < 1 || limit > 50) throw new IllegalArgumentException("limit must be between 1 and 50");
        var knownVideoIds = new HashSet<String>();
        account.likedVideos().items().forEach(video -> knownVideoIds.add(video.videoId()));
        account.playlistVideos().items().forEach(video -> knownVideoIds.add(video.videoId()));

        var unique = new LinkedHashSet<String>();
        var scored = new ArrayList<Scored>();
        for (var candidate : candidates) {
            if (knownVideoIds.contains(candidate.videoId()) || excludedVideoIds.contains(candidate.videoId())
                    || !unique.add(candidate.videoId())) continue;
            var item = score(profile, candidate);
            if (!item.signals().isEmpty()) scored.add(item);
        }
        scored.sort((left, right) -> {
            int scoreOrder = Double.compare(right.score(), left.score());
            return scoreOrder != 0 ? scoreOrder : left.video().videoId().compareTo(right.video().videoId());
        });

        var selected = new ArrayList<Scored>();
        var remaining = new ArrayList<Scored>();
        var selectedChannels = new HashSet<String>();
        for (var item : scored) {
            if (selectedChannels.add(channelKey(item.video()))) selected.add(item);
            else remaining.add(item);
            if (selected.size() == limit) break;
        }
        if (selected.size() < limit) {
            for (var item : remaining) {
                selected.add(item);
                if (selected.size() == limit) break;
            }
        }
        return selected.stream().map(item -> new VideoRecommendation(item.video().videoId(),
                item.video().title(), item.video().channelTitle(), item.video().url(), item.score(), item.signals(),
                item.signalSources())).toList();
    }

    private static String channelKey(VideoMetadata video) {
        if (video.channelId() != null && !video.channelId().isBlank()) return video.channelId();
        if (video.channelTitle() != null && !video.channelTitle().isBlank()) {
            return video.channelTitle().trim().toLowerCase(Locale.ROOT);
        }
        return "unknown:" + video.videoId();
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
        var signalSources = new LinkedHashMap<String, List<String>>();
        for (var entry : profile.terms().entrySet()) {
            var candidateWeight = candidateTerms.get(entry.getKey());
            if (candidateWeight != null) {
                dot += entry.getValue() * candidateWeight;
                var signal = "term:" + entry.getKey();
                signals.add(signal);
                addSources(signalSources, signal, profile.termSources());
            }
        }
        double lexical = profileNorm == 0 || candidateNorm == 0 ? 0 : dot / Math.sqrt(profileNorm * candidateNorm);

        double categoryScore = 0;
        if (video.categoryId() != null && profile.categories().containsKey(video.categoryId())) {
            categoryScore = 1;
            var signal = "category:" + video.categoryId();
            signals.add(signal);
            addSources(signalSources, signal, profile.categorySources());
        }
        double channelScore = 0;
        if (video.channelId() != null && profile.channels().containsKey(video.channelId())) {
            channelScore = 1;
            var signal = "channel:" + video.channelId();
            signals.add(signal);
            addSources(signalSources, signal, profile.channelSources());
        }

        double score = 0;
        double totalWeight = 0;
        if (!profile.terms().isEmpty()) { score += lexical * 0.70; totalWeight += 0.70; }
        if (!profile.categories().isEmpty()) { score += categoryScore * 0.15; totalWeight += 0.15; }
        if (!profile.channels().isEmpty()) { score += channelScore * 0.15; totalWeight += 0.15; }
        return new Scored(video, totalWeight == 0 ? 0 : score / totalWeight, List.copyOf(signals),
                Map.copyOf(signalSources));
    }

    private static void addSources(Map<String, List<String>> result, String signal,
                                   Map<String, List<String>> sources) {
        var value = sources.get(signal.substring(signal.indexOf(':') + 1));
        if (value != null && !value.isEmpty()) result.put(signal, value);
    }

    private static void addTokens(String text, double weight, Map<String, Double> result) {
        for (var token : InterestText.tokens(text)) result.merge(token, weight, Double::sum);
    }

    private record Scored(VideoMetadata video, double score, List<String> signals,
                          Map<String, List<String>> signalSources) { }
}
