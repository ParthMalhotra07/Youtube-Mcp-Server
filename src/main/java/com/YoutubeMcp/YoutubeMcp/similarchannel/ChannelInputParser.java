package com.YoutubeMcp.YoutubeMcp.similarchannel;

import java.net.URI;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Parses and validates a channel URL, @handle, or bare channel ID into a resolvable form (FR-2).
 *
 * <p>Supported input forms:
 * <ul>
 *   <li>Bare channel ID starting with {@code UC} (24 characters): {@code UC...}
 *   <li>Bare {@code @handle}: {@code @SomeChannel}
 *   <li>Canonical URL: {@code https://www.youtube.com/channel/UC...}
 *   <li>Handle URL: {@code https://www.youtube.com/@SomeChannel}
 *   <li>Legacy username URL: {@code https://www.youtube.com/user/SomeUser}
 * </ul>
 *
 * <p>Custom {@code /c/} and bare vanity URLs cannot be resolved through the
 * official YouTube Data API v3 and fail with a clear message asking for a handle or canonical URL.
 */
public final class ChannelInputParser {

    /** YouTube channel IDs start with "UC" and are 24 characters. */
    private static final Pattern CHANNEL_ID = Pattern.compile("UC[a-zA-Z0-9_-]{22}");
    /** Handle pattern: @ followed by 2..64 allowed characters. */
    private static final Pattern HANDLE = Pattern.compile("@[\\p{L}\\p{M}\\p{N}._·-]{2,64}");
    private static final Pattern USERNAME = Pattern.compile("[A-Za-z0-9_-]{1,64}");
    private static final Set<String> SCHEMES = Set.of("http", "https");
    private static final Set<String> YOUTUBE_HOSTS =
            Set.of("youtube.com", "www.youtube.com", "m.youtube.com", "music.youtube.com");

    static final int MAX_INPUT_LENGTH = 2048;

    private ChannelInputParser() {
    }

    public sealed interface ParsedInput {
        record ById(String channelId) implements ParsedInput {}
        record ByHandle(String handle) implements ParsedInput {}
        record ByUsername(String username) implements ParsedInput {}
    }

    /** True if {@code candidate} is a well-formed 24-character YouTube channel ID. */
    public static boolean isChannelId(String candidate) {
        return candidate != null && CHANNEL_ID.matcher(candidate).matches();
    }

    /**
     * Parses the input string into a channel ID, handle, or legacy username.
     *
     * @return {@code Optional.empty()} if the input is null or blank; otherwise a resolved input type
     * @throws ChannelInputException if the input is malformed or an unresolvable URL format
     */
    public static Optional<ParsedInput> parse(String input) {
        if (input == null || input.isBlank()) {
            return Optional.empty();
        }
        String trimmed = input.strip();
        if (trimmed.length() > MAX_INPUT_LENGTH) {
            throw new ChannelInputException(ChannelErrorCode.INPUT_TOO_LONG);
        }

        if (looksLikeUrl(trimmed)) {
            return Optional.of(fromUrl(trimmed));
        }
        if (trimmed.startsWith("@")) {
            if (!HANDLE.matcher(trimmed).matches()) {
                throw new ChannelInputException(ChannelErrorCode.INVALID_HANDLE);
            }
            return Optional.of(new ParsedInput.ByHandle(trimmed));
        }
        if (CHANNEL_ID.matcher(trimmed).matches()) {
            return Optional.of(new ParsedInput.ById(trimmed));
        }
        throw new ChannelInputException(ChannelErrorCode.INVALID_CHANNEL_ID);
    }

    private static boolean looksLikeUrl(String text) {
        return text.contains("/") || text.contains("?") || text.contains(":")
                || (text.contains(".") && !text.startsWith("@"));
    }

    private static ParsedInput fromUrl(String text) {
        URI uri;
        try {
            uri = URI.create(text);
        } catch (IllegalArgumentException e) {
            throw new ChannelInputException(ChannelErrorCode.UNSUPPORTED_URL);
        }
        String scheme = uri.getScheme();
        String host = uri.getHost();
        if (scheme == null || host == null || uri.getUserInfo() != null
                || !SCHEMES.contains(scheme.toLowerCase(Locale.ROOT))) {
            throw new ChannelInputException(ChannelErrorCode.UNSUPPORTED_URL);
        }
        if (!YOUTUBE_HOSTS.contains(host.toLowerCase(Locale.ROOT))) {
            throw new ChannelInputException(ChannelErrorCode.UNSUPPORTED_URL);
        }
        String path = uri.getPath() == null ? "" : uri.getPath();
        if (path.startsWith("/channel/")) {
            String segment = firstSegment(path.substring("/channel/".length()));
            if (!CHANNEL_ID.matcher(segment).matches()) {
                throw new ChannelInputException(ChannelErrorCode.INVALID_CHANNEL_ID);
            }
            return new ParsedInput.ById(segment);
        }
        if (path.startsWith("/user/")) {
            String username = firstSegment(path.substring("/user/".length()));
            if (!USERNAME.matcher(username).matches()) {
                throw new ChannelInputException(ChannelErrorCode.UNSUPPORTED_URL);
            }
            return new ParsedInput.ByUsername(username);
        }
        if (path.startsWith("/@")) {
            String segment = firstSegment(path.substring(1)); // keeps leading '@'
            if (!HANDLE.matcher(segment).matches()) {
                throw new ChannelInputException(ChannelErrorCode.INVALID_HANDLE);
            }
            return new ParsedInput.ByHandle(segment);
        }
        throw new ChannelInputException(ChannelErrorCode.UNSUPPORTED_URL);
    }

    private static String firstSegment(String path) {
        int slash = path.indexOf('/');
        return slash < 0 ? path : path.substring(0, slash);
    }
}
