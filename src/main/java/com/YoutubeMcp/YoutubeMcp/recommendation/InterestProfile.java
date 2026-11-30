package com.YoutubeMcp.YoutubeMcp.recommendation;

import java.util.List;
import java.util.Map;

/** Weighted interests inferred only from authorised account metadata. */
public record InterestProfile(Map<String, Double> terms,
                              Map<String, Double> categories,
                              Map<String, Double> channels,
                              Map<String, List<String>> termSources,
                              Map<String, List<String>> categorySources,
                              Map<String, List<String>> channelSources,
                              List<String> disclosures,
                              boolean personalised) {
    public InterestProfile {
        terms = Map.copyOf(terms);
        categories = Map.copyOf(categories);
        channels = Map.copyOf(channels);
        termSources = immutableSources(termSources);
        categorySources = immutableSources(categorySources);
        channelSources = immutableSources(channelSources);
        disclosures = List.copyOf(disclosures);
        if (personalised && terms.isEmpty() && categories.isEmpty() && channels.isEmpty()) {
            throw new IllegalArgumentException("A personalised profile must contain at least one signal");
        }
    }

    /** Keeps callers that construct profiles directly independent of provenance details. */
    public InterestProfile(Map<String, Double> terms, Map<String, Double> categories,
                           Map<String, Double> channels, List<String> disclosures,
                           boolean personalised) {
        this(terms, categories, channels, Map.of(), Map.of(), Map.of(), disclosures, personalised);
    }

    private static Map<String, List<String>> immutableSources(Map<String, List<String>> sources) {
        return sources.entrySet().stream().collect(java.util.stream.Collectors.toUnmodifiableMap(
                Map.Entry::getKey, entry -> List.copyOf(entry.getValue())));
    }
}
