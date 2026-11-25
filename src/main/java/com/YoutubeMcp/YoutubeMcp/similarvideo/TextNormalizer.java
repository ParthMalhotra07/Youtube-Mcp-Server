package com.YoutubeMcp.YoutubeMcp.similarvideo;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Turns free text (titles, tags, descriptions) into comparable word tokens: Unicode-normalised,
 * lower case, without links or punctuation, and without common English filler words.
 *
 * <p>Missing, blank, or all-filler text gives no tokens. Input is cut at
 * {@value #MAX_INPUT_LENGTH} characters so one huge text cannot make scoring slow.
 */
public final class TextNormalizer {

    static final int MAX_INPUT_LENGTH = 20_000;

    private static final Pattern URL = Pattern.compile("(https?://|www\\.)\\S+");

    /**
     * Anything that is not a letter, a combining mark or a digit. Marks must stay inside a word:
     * in Hindi, Thai and many other scripts vowel signs are marks, so splitting on them cuts
     * words into single letters.
     */
    private static final Pattern SEPARATOR = Pattern.compile("[^\\p{L}\\p{M}\\p{N}]+");

    private static final Set<String> STOP_WORDS = Set.of(
            "a", "about", "after", "again", "all", "also", "am", "an", "and", "any", "are", "as", "at",
            "be", "because", "been", "before", "being", "but", "by", "can", "could", "did", "do", "does",
            "doing", "down", "during", "each", "few", "for", "from", "further", "had", "has", "have",
            "having", "he", "her", "here", "hers", "him", "his", "how", "i", "if", "in", "into", "is",
            "it", "its", "just", "me", "more", "most", "my", "no", "nor", "not", "now", "of", "off", "on",
            "once", "only", "or", "other", "our", "ours", "out", "over", "own", "same", "she", "should",
            "so", "some", "such", "than", "that", "the", "their", "theirs", "them", "then", "there",
            "these", "they", "this", "those", "through", "to", "too", "under", "until", "up", "very",
            "was", "we", "were", "what", "when", "where", "which", "while", "who", "whom", "why", "will",
            "with", "would", "you", "your", "yours");

    private static final int MIN_TOKEN_LENGTH = 2;

    private TextNormalizer() {
    }

    public static List<String> tokenize(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        String limited = text.length() > MAX_INPUT_LENGTH ? text.substring(0, MAX_INPUT_LENGTH) : text;
        String normalized = Normalizer.normalize(limited, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
        String withoutLinks = URL.matcher(normalized).replaceAll(" ");

        List<String> tokens = new ArrayList<>();
        for (String token : SEPARATOR.split(withoutLinks)) {
            if (token.length() >= MIN_TOKEN_LENGTH && !STOP_WORDS.contains(token)) {
                tokens.add(token);
            }
        }
        return tokens;
    }
}
