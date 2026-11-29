package com.YoutubeMcp.YoutubeMcp.similarvideo;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Cleans everything that comes from the YouTube API before the rest of the feature sees it
 * (NFR-SEC05). Video titles, tags and descriptions are written by strangers, so they are treated
 * as untrusted data: text is stripped of control and invisible characters and length-capped, and
 * identifiers must have the exact expected shape. Nothing in metadata is ever used as an
 * instruction, a command, a URL or a query without encoding.
 */
public final class MetadataSanitizer {

    static final int MAX_TITLE_LENGTH = 200;
    static final int MAX_DESCRIPTION_LENGTH = 5_000;
    static final int MAX_NAME_LENGTH = 200;
    static final int MAX_TAGS = 50;
    static final int MAX_TAG_LENGTH = 100;

    private static final Pattern IDENTIFIER = Pattern.compile("[A-Za-z0-9_-]{1,64}");
    private static final Pattern LANGUAGE = Pattern.compile("[A-Za-z]{2,3}(-[A-Za-z0-9]{2,8}){0,3}");
    /** Unicode-aware, so non-breaking and other exotic spaces collapse like normal ones. */
    private static final Pattern WHITESPACE = Pattern.compile("\\s+", Pattern.UNICODE_CHARACTER_CLASS);

    private MetadataSanitizer() {
    }

    /**
     * @return the cleaned video, or empty if its id is not a well-formed video ID, in which case
     *         the video must not be used: the id ends up in links
     */
    public static Optional<VideoMetadata> sanitize(VideoMetadata video) {
        if (!VideoIdParser.isVideoId(video.id())) {
            return Optional.empty();
        }
        return Optional.of(new VideoMetadata(
                video.id(),
                clean(video.title(), MAX_TITLE_LENGTH),
                clean(video.description(), MAX_DESCRIPTION_LENGTH),
                cleanTags(video.tags()),
                identifier(video.categoryId()),
                identifier(video.channelId()),
                cleanOrNull(video.channelTitle(), MAX_NAME_LENGTH),
                video.publishedAt(),
                video.duration() == null || video.duration().isNegative() ? null : video.duration(),
                language(video.defaultLanguage())));
    }

    /**
     * Removes characters that are invisible or can disguise text, turns control characters into
     * spaces, collapses whitespace and caps the length.
     */
    public static String clean(String text, int maxLength) {
        if (text == null) {
            return "";
        }
        StringBuilder out = new StringBuilder(Math.min(text.length(), maxLength + 16));
        text.codePoints().forEach(cp -> {
            if (Character.getType(cp) == Character.CONTROL) {
                out.append(' ');
            } else if (!isInvisibleOrUnsafe(cp)) {
                out.appendCodePoint(cp);
            }
        });
        String collapsed = WHITESPACE.matcher(out).replaceAll(" ").strip();
        return truncate(collapsed, maxLength);
    }

    private static String cleanOrNull(String text, int maxLength) {
        String cleaned = clean(text, maxLength);
        return cleaned.isEmpty() ? null : cleaned;
    }

    private static List<String> cleanTags(List<String> tags) {
        List<String> cleaned = new ArrayList<>();
        if (tags == null) {
            return cleaned;
        }
        for (String tag : tags) {
            String value = clean(tag, MAX_TAG_LENGTH);
            if (!value.isEmpty()) {
                cleaned.add(value);
                if (cleaned.size() == MAX_TAGS) {
                    break;
                }
            }
        }
        return List.copyOf(cleaned);
    }

    private static String identifier(String value) {
        return value != null && IDENTIFIER.matcher(value).matches() ? value : null;
    }

    private static String language(String value) {
        return value != null && value.length() <= 35 && LANGUAGE.matcher(value).matches() ? value : null;
    }

    /**
     * Zero-width and other format characters, direction overrides, invisible "tag" characters
     * (used to hide text), lone surrogates, private-use and unassigned code points.
     *
     * <p>Zero-width joiner and non-joiner are kept: they are part of real words in Persian and in
     * Indic scripts.
     */
    private static boolean isInvisibleOrUnsafe(int cp) {
        if (cp == 0x200C || cp == 0x200D) {
            return false;
        }
        if (cp >= 0xE0100 && cp <= 0xE01EF) { // variation selectors supplement, used to hide data
            return true;
        }
        return switch (Character.getType(cp)) {
            case Character.FORMAT, Character.SURROGATE, Character.PRIVATE_USE, Character.UNASSIGNED -> true;
            default -> false;
        };
    }

    private static String truncate(String text, int maxLength) {
        if (text.codePointCount(0, text.length()) <= maxLength) {
            return text;
        }
        return text.substring(0, text.offsetByCodePoints(0, maxLength)).stripTrailing();
    }
}
