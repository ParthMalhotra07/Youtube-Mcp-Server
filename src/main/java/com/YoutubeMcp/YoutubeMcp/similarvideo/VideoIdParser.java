package com.YoutubeMcp.YoutubeMcp.similarvideo;

import java.net.URI;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Extracts and validates the 11-character YouTube video ID from a URL or a bare ID (FR-01).
 *
 * <p>Supported forms: {@code watch?v=}, {@code youtu.be/}, {@code /shorts/},
 * {@code /embed/}, {@code /live/}, {@code m.} and {@code music.} hosts, or a bare ID.
 * Input is untrusted: only an allowlisted host over http(s) is accepted and the result
 * must match {@code [A-Za-z0-9_-]{11}} exactly.
 */
public final class VideoIdParser {

    static final int MAX_INPUT_LENGTH = 2048;

    private static final Pattern VIDEO_ID = Pattern.compile("[A-Za-z0-9_-]{11}");
    private static final Set<String> SCHEMES = Set.of("http", "https");
    private static final Set<String> YOUTUBE_HOSTS =
            Set.of("youtube.com", "www.youtube.com", "m.youtube.com", "music.youtube.com");
    private static final Set<String> SHORT_HOSTS = Set.of("youtu.be", "www.youtu.be");
    private static final String[] PATH_PREFIXES = {"/shorts/", "/embed/", "/live/", "/v/"};

    private VideoIdParser() {
    }

    public static String extract(String input) {
        if (input == null || input.isBlank()) {
            throw new InvalidVideoIdException(ErrorCode.EMPTY_INPUT);
        }
        if (input.length() > MAX_INPUT_LENGTH) {
            throw new InvalidVideoIdException(ErrorCode.INPUT_TOO_LONG);
        }
        String text = input.trim();
        String id = looksLikeUrl(text) ? fromUrl(text) : text;
        if (id == null || !VIDEO_ID.matcher(id).matches()) {
            throw new InvalidVideoIdException(ErrorCode.INVALID_VIDEO_ID);
        }
        return id;
    }

    /** True if the text is exactly a well-formed video ID (11 characters: letters, digits, '-' or '_'). */
    static boolean isVideoId(String candidate) {
        return candidate != null && VIDEO_ID.matcher(candidate).matches();
    }

    private static boolean looksLikeUrl(String text) {
        return text.contains("/") || text.contains("?") || text.contains(":") || text.contains(".");
    }

    private static String fromUrl(String text) {
        URI uri;
        try {
            uri = URI.create(text);
        } catch (IllegalArgumentException e) {
            throw new InvalidVideoIdException(ErrorCode.UNSUPPORTED_URL);
        }
        String scheme = uri.getScheme();
        String host = uri.getHost();
        if (scheme == null || host == null || !SCHEMES.contains(scheme.toLowerCase(Locale.ROOT))) {
            throw new InvalidVideoIdException(ErrorCode.UNSUPPORTED_URL);
        }
        host = host.toLowerCase(Locale.ROOT);
        String path = uri.getPath() == null ? "" : uri.getPath();

        if (SHORT_HOSTS.contains(host)) {
            return path.length() > 1 ? firstSegment(path.substring(1)) : null;
        }
        if (!YOUTUBE_HOSTS.contains(host)) {
            throw new InvalidVideoIdException(ErrorCode.UNSUPPORTED_URL);
        }
        for (String prefix : PATH_PREFIXES) {
            if (path.startsWith(prefix)) {
                return firstSegment(path.substring(prefix.length()));
            }
        }
        return queryParam(uri.getRawQuery(), "v");
    }

    private static String firstSegment(String path) {
        int slash = path.indexOf('/');
        return slash < 0 ? path : path.substring(0, slash);
    }

    private static String queryParam(String query, String name) {
        if (query == null) {
            return null;
        }
        for (String pair : query.split("&")) {
            if (pair.startsWith(name + "=")) {
                return pair.substring(name.length() + 1);
            }
        }
        return null;
    }
}
