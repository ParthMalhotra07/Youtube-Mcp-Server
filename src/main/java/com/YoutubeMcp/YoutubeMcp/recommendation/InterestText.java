package com.YoutubeMcp.YoutubeMcp.recommendation;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** Shared normalization keeps profile creation and candidate scoring comparable. */
final class InterestText {
    private static final Pattern TOKEN = Pattern.compile("[\\p{L}\\p{M}\\p{N}]{2,}");
    private static final Pattern URL_OR_EMAIL = Pattern.compile("(?i)(?:https?://|www\\.)\\S+|\\b[\\w.+-]+@[\\w.-]+\\.[a-z]{2,}\\b");
    private static final Set<String> STOP_WORDS = Set.of(
            "a", "about", "after", "again", "all", "also", "am", "an", "and", "any", "are", "as", "at",
            "back", "be", "because", "been", "before", "being", "between", "both", "but", "by", "can",
            "come", "could", "did", "do", "does", "down", "during", "each", "even", "every", "for",
            "from", "get", "got", "had", "has", "have", "he", "her", "here", "him", "his", "how", "i",
            "if", "in", "into", "is", "it", "its", "just", "me", "more", "most", "my", "new", "no",
            "not", "of", "on", "one", "only", "or", "other", "our", "out", "over", "same", "she",
            "should", "so", "some", "such", "than", "that", "the", "their", "them", "then", "there",
            "these", "they", "this", "those", "through", "to", "too", "up", "us", "very", "was", "we",
            "were", "what", "when", "where", "which", "while", "who", "will", "with", "would", "you",
            "your", "youtube", "video", "videos", "channel", "watch", "subscribe", "short", "shorts",
            "official", "welcome", "thanks", "thank", "please", "visit", "follow", "link", "links",
            "viral", "trending", "trend", "like", "share", "comment", "comments", "copyright",
            "infringement", "infringing", "disclaimer", "disclaimers", "fair", "purposes", "purpose",
            "section", "statute", "reserved", "rights", "permission", "credit", "facebook", "instagram",
            "twitter", "gmail", "business", "contact", "content", "owner", "owners", "reused", "non",
            "otherwise", "profit", "reporting", "intended", "allowance", "permitted", "works", "under",
            "use", "used", "using", "email", "don", "ll", "ki", "hai", "toh", "aapko", "mein",
            "ka", "ke", "ko", "aur", "se", "par", "की", "का", "के", "है", "को", "और", "से", "में", "पर");

    private InterestText() { }

    static List<String> tokens(String text) {
        if (text == null || text.isBlank()) return List.of();
        var normalized = Normalizer.normalize(text, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
        normalized = URL_OR_EMAIL.matcher(normalized).replaceAll(" ");
        var matcher = TOKEN.matcher(normalized);
        var result = new ArrayList<String>();
        while (matcher.find()) {
            var token = matcher.group();
            if (!STOP_WORDS.contains(token) && !token.chars().allMatch(Character::isDigit)) result.add(token);
        }
        return result;
    }
}
