package com.YoutubeMcp.YoutubeMcp.recommendation;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** Shared normalization keeps profile creation and candidate scoring comparable. */
final class InterestText {
    private static final Pattern TOKEN = Pattern.compile("[\\p{L}\\p{N}]{2,}");
    private static final Set<String> STOP_WORDS = Set.of("about", "after", "again", "also", "and", "are", "because",
            "been", "before", "being", "between", "but", "can", "could", "from", "have", "into", "its",
            "more", "most", "only", "other", "our", "out", "should", "some", "such", "than", "that",
            "the", "their", "them", "then", "there", "these", "they", "this", "those", "through", "under", "very",
            "was", "were", "what", "when", "where", "which", "while", "with", "would", "your", "youtube",
            "video", "videos", "channel", "watch", "subscribe");

    private InterestText() { }

    static List<String> tokens(String text) {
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
