package com.YoutubeMcp.YoutubeMcp.recommendation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Builds deterministic metadata signals; external text is tokenised as data, never instructions. */
public final class InterestProfileBuilder {
    private static final double LIKE_WEIGHT = 2.0;
    private static final double PLAYLIST_WEIGHT = 1.5;
    private static final double SUBSCRIPTION_WEIGHT = 1.0;
    private static final double SUBSCRIPTION_DESCRIPTION_WEIGHT = 0.2;
    private static final double VIDEO_DESCRIPTION_WEIGHT = 0.25;
    private static final int MAX_SUBSCRIPTION_DESCRIPTION_TERMS = 30;
    private static final int MAX_VIDEO_DESCRIPTION_TERMS = 40;

    public InterestProfile build(AccountSources sources) {
        return build(sources, null);
    }

    /** A supplied topic provides searchable terms when account metadata has none. */
    public InterestProfile build(AccountSources sources, String fallbackTopic) {
        var terms = new HashMap<String, Double>();
        var categories = new HashMap<String, Double>();
        var channels = new HashMap<String, Double>();
        var termSources = new HashMap<String, Set<String>>();
        var categorySources = new HashMap<String, Set<String>>();
        var channelSources = new HashMap<String, Set<String>>();
        var disclosures = new ArrayList<>(sources.disclosures());

        addVideos(sources.likedVideos(), LIKE_WEIGHT, "liked videos", terms, categories, channels,
                termSources, categorySources, channelSources);
        addVideos(sources.playlistVideos(), PLAYLIST_WEIGHT, "playlists", terms, categories, channels,
                termSources, categorySources, channelSources);
        for (var source : List.of(sources.likedVideos(), sources.playlistVideos())) {
            if (source.items().stream().anyMatch(InterestProfileBuilder::hasNoProfileMetadata)) {
                disclosures.add("Some account videos had no usable metadata and did not contribute to the profile.");
                break;
            }
        }
        for (var source : List.of(sources.likedVideos(), sources.playlistVideos())) {
            if (source.status() == SourceData.Status.PARTIAL || source.status() == SourceData.Status.INACCESSIBLE) {
                disclosures.add("The interest profile may be incomplete because some account video metadata was unavailable.");
                break;
            }
        }
        if (sources.subscriptions().status() == SourceData.Status.PARTIAL
                || sources.subscriptions().status() == SourceData.Status.INACCESSIBLE) {
            disclosures.add("Channel interests may be incomplete because subscriptions could not be fully read.");
        }
        for (var channel : sources.subscriptions().items()) {
            addTokens(channel.title(), SUBSCRIPTION_WEIGHT, terms, termSources, "subscriptions", Integer.MAX_VALUE);
            addTokens(channel.description(), SUBSCRIPTION_DESCRIPTION_WEIGHT, terms, termSources,
                    "subscriptions", MAX_SUBSCRIPTION_DESCRIPTION_TERMS);
            if (channel.channelId() != null && !channel.channelId().isBlank()) {
                channels.merge(channel.channelId(), SUBSCRIPTION_WEIGHT, Double::sum);
                addSource(channelSources, channel.channelId(), "subscriptions");
            }
        }

        boolean personalised = !terms.isEmpty() || !categories.isEmpty() || !channels.isEmpty();
        if (terms.isEmpty()) {
            if (fallbackTopic != null && !fallbackTopic.isBlank()) {
                addTokens(fallbackTopic, 1.0, terms, termSources, "supplied topic", Integer.MAX_VALUE);
                if (!terms.isEmpty()) {
                    if (personalised) {
                        disclosures.add("Account metadata had no searchable text; the supplied topic drives candidate discovery while available account signals may affect ranking.");
                    } else {
                        disclosures.add("No usable account data was available; suggestions use the supplied topic and are not personalised.");
                    }
                }
            }
            if (terms.isEmpty()) {
                disclosures.add(personalised
                        ? "Account metadata had no searchable text; provide a topic to find candidates."
                        : "No usable account data or topic was available; personalised recommendations cannot be produced.");
            }
            if (!personalised) {
                disclosures.add("Recommendations from this profile are non-personalised.");
            }
        }
        return new InterestProfile(terms, categories, channels, freeze(termSources), freeze(categorySources),
                freeze(channelSources), disclosures, personalised);
    }

    private static boolean hasNoProfileMetadata(VideoMetadata video) {
        return tokens(video.title()).isEmpty() && tokens(video.description()).isEmpty()
                && (video.tags() == null || video.tags().stream().allMatch(tag -> tokens(tag).isEmpty()))
                && (video.categoryId() == null || video.categoryId().isBlank())
                && (video.channelId() == null || video.channelId().isBlank());
    }

    private static void addVideos(SourceData<VideoMetadata> source, double weight, String sourceName,
                                  Map<String, Double> terms, Map<String, Double> categories,
                                  Map<String, Double> channels, Map<String, Set<String>> termSources,
                                  Map<String, Set<String>> categorySources, Map<String, Set<String>> channelSources) {
        for (var video : source.items()) {
            addTokens(video.title(), weight * 2, terms, termSources, sourceName, Integer.MAX_VALUE);
            addTokens(video.description(), weight * VIDEO_DESCRIPTION_WEIGHT, terms, termSources,
                    sourceName, MAX_VIDEO_DESCRIPTION_TERMS);
            if (video.tags() != null) video.tags().forEach(tag ->
                    addTokens(tag, weight * 2, terms, termSources, sourceName, Integer.MAX_VALUE));
            if (video.categoryId() != null && !video.categoryId().isBlank()) {
                categories.merge(video.categoryId(), weight, Double::sum);
                addSource(categorySources, video.categoryId(), sourceName);
            }
            if (video.channelId() != null && !video.channelId().isBlank()) {
                channels.merge(video.channelId(), weight, Double::sum);
                addSource(channelSources, video.channelId(), sourceName);
            }
        }
    }

    private static void addTokens(String text, double weight, Map<String, Double> result,
                                  Map<String, Set<String>> sources, String source, int limit) {
        int count = 0;
        for (var token : new LinkedHashSet<>(tokens(text))) {
            if (count++ >= limit) break;
            result.merge(token, weight, Double::sum);
            addSource(sources, token, source);
        }
    }

    private static void addSource(Map<String, Set<String>> sources, String signal, String source) {
        sources.computeIfAbsent(signal, ignored -> new LinkedHashSet<>()).add(source);
    }

    private static Map<String, List<String>> freeze(Map<String, Set<String>> sources) {
        var frozen = new HashMap<String, List<String>>();
        sources.forEach((signal, names) -> frozen.put(signal, List.copyOf(names)));
        return Map.copyOf(frozen);
    }

    private static List<String> tokens(String text) { return InterestText.tokens(text); }
}
