package com.YoutubeMcp.YoutubeMcp.similarvideo;

import java.net.URI;

/**
 * Extracts the 11-character YouTube video ID from a URL or a bare ID (FR-01).
 *
 * <p>Supported forms: {@code watch?v=}, {@code youtu.be/}, {@code /shorts/},
 * {@code /embed/}, {@code /live/}, {@code m.} and {@code music.} hosts, or a bare ID.
 */
public final class VideoIdParser {

    private static final String[] PATH_PREFIXES = {"/shorts/", "/embed/", "/live/", "/v/"};

    private VideoIdParser() {
    }

    public static String extract(String input) {
        String text = input.trim();
        if (!text.contains("/") && !text.contains("?")) {
            return text; // bare ID
        }
        URI uri = URI.create(text);
        String path = uri.getPath();

        if (uri.getHost().endsWith("youtu.be")) {
            return firstSegment(path.substring(1));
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
        for (String pair : query.split("&")) {
            if (pair.startsWith(name + "=")) {
                return pair.substring(name.length() + 1);
            }
        }
        return null;
    }
}
