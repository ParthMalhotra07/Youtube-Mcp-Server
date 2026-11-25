package com.YoutubeMcp.YoutubeMcp.recommendation;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** Builds deterministic metadata signals; external text is tokenised as data, never instructions. */
public final class InterestProfileBuilder {
    private static final Pattern TOKEN = Pattern.compile("[\\p{L}\\p{N}]{2,}");
    private static final Set<String> STOP_WORDS = Set.of("about", "after", "again", "also", "and", "are", "because",
            "been", "before", "being", "between", "but", "can", "could", "from", "have", "into", "its",
            "more", "most", "only", "other", "our", "out", "should", "some", "such", "than", "that",
            "their", "them", "then", "there", "these", "they", "this", "those", "through", "under", "very",
            "was", "were", "what", "when", "where", "which", "while", "with", "would", "your", "youtube",
            "video", "videos", "channel", "watch", "subscribe");
    private static final double LIKE_WEIGHT = 2.0;
    private static final double PLAYLIST_WEIGHT = 1.5;
    private static final double SUBSCRIPTION_WEIGHT = 1.0;

    public InterestProfile build(AccountSources sources) {
        return build(sources, null);
    }

    /** A supplied topic is used only when no authorised account signal is available. */
    public InterestProfile build(AccountSources sources, String fallbackTopic) {
        var terms = new HashMap<String, Double>();
        var categories = new HashMap<String, Double>();
        var channels = new HashMap<String, Double>();
        var disclosures = new ArrayList<>(sources.disclosures());

        addVideos(sources.likedVideos(), LIKE_WEIGHT, terms, categories, channels);
        addVideos(sources.playlistVideos(), PLAYLIST_WEIGHT, terms, categories, channels);
        for (var source : List.of(sources.likedVideos(), sources.playlistVideos())) {
            if (source.items().stream().anyMatch(video -> hasNoProfileMetadata(video))) {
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
        for (var source : List.of(sources.subscriptions())) {
            if (source.status() == SourceData.Status.PARTIAL || source.status() == SourceData.Status.INACCESSIBLE) {
                disclosures.add("Channel interests may be incomplete because subscriptions could not be fully read.");
                break;
            }
        }
        for (var channel : sources.subscriptions().items()) {
            addTokens(channel.title(), SUBSCRIPTION_WEIGHT, terms);
            addTokens(channel.description(), SUBSCRIPTION_WEIGHT, terms);
            if (channel.channelId() != null && !channel.channelId().isBlank()) {
                channels.merge(channel.channelId(), SUBSCRIPTION_WEIGHT, Double::sum);
            }
        }

        boolean personalised = !terms.isEmpty() || !categories.isEmpty() || !channels.isEmpty();
        if (!personalised) {
            if (fallbackTopic != null && !fallbackTopic.isBlank()) {
                addTokens(fallbackTopic, 1.0, terms);
                if (!terms.isEmpty()) {
                    disclosures.add("No usable account data was available; suggestions use the supplied topic and are not personalised.");
                }
            }
            if (terms.isEmpty()) {
                disclosures.add("No usable account data or topic was available; personalised recommendations cannot be produced.");
            }
            disclosures.add("Recommendations from this profile are non-personalised.");
        }
        return new InterestProfile(terms, categories, channels, disclosures, personalised);
    }

    private static boolean hasNoProfileMetadata(VideoMetadata video) {
        return tokens(video.title()).isEmpty() && tokens(video.description()).isEmpty()
                && (video.tags() == null || video.tags().stream().allMatch(tag -> tokens(tag).isEmpty()))
                && (video.categoryId() == null || video.categoryId().isBlank())
                && (video.channelId() == null || video.channelId().isBlank());
    }

    private static void addVideos(SourceData<VideoMetadata> source, double weight,
                                  Map<String, Double> terms, Map<String, Double> categories,
                                  Map<String, Double> channels) {
        for (var video : source.items()) {
            addTokens(video.title(), weight * 2, terms);
            addTokens(video.description(), weight, terms);
            if (video.tags() != null) video.tags().forEach(tag -> addTokens(tag, weight * 2, terms));
            if (video.categoryId() != null && !video.categoryId().isBlank()) {
                categories.merge(video.categoryId(), weight, Double::sum);
            }
            if (video.channelId() != null && !video.channelId().isBlank()) {
                channels.merge(video.channelId(), weight, Double::sum);
            }
        }
    }

    private static void addTokens(String text, double weight, Map<String, Double> terms) {
        for (var token : tokens(text)) terms.merge(token, weight, Double::sum);
    }

    private static List<String> tokens(String text) {
        if (text == null || text.isBlank()) return List.of();
        var normalized = Normalizer.normalize(text, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
        var matcher = TOKEN.matcher(normalized);
        var result = new ArrayList<String>();
        while (matcher.find()) {
            var token = matcher.group();
            if (!STOP_WORDS.contains(token)) result.add(token);
        }
        return result;
    }
}
