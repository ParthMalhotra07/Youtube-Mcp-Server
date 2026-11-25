package com.YoutubeMcp.YoutubeMcp.recommendation;

import java.util.List;
import java.util.Map;

/** Weighted interests inferred only from authorised account metadata. */
public record InterestProfile(Map<String, Double> terms,
                              Map<String, Double> categories,
                              Map<String, Double> channels,
                              List<String> disclosures,
                              boolean personalised) {
    public InterestProfile {
        terms = Map.copyOf(terms);
        categories = Map.copyOf(categories);
        channels = Map.copyOf(channels);
        disclosures = List.copyOf(disclosures);
        if (personalised && terms.isEmpty() && categories.isEmpty() && channels.isEmpty()) {
            throw new IllegalArgumentException("A personalised profile must contain at least one signal");
        }
    }
}
