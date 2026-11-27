package com.YoutubeMcp.YoutubeMcp.similarvideo;

import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Removes secrets from text before it is logged (NFR-SEC02). Used for anything that comes from
 * outside this code, such as exception messages from libraries, which could contain a URL, a header
 * or a response body.
 *
 * <p>It removes the configured API key wherever it appears, anything shaped like a Google API key,
 * {@code key=} and {@code access_token=} URL parameters, bearer tokens, and {@code x-goog-api-key}
 * values. Exceptions are logged with {@link #describe}, not as raw stack traces, because a raw trace
 * prints every message unredacted.
 */
public final class LogRedaction {

    static final String REDACTED = "<redacted>";
    /** Shorter strings are not registered: redacting them everywhere would mangle normal log text. */
    static final int MIN_SECRET_LENGTH = 8;
    private static final int MAX_CAUSES = 5;

    private static final Set<String> SECRETS = new CopyOnWriteArraySet<>();
    private static final Pattern GOOGLE_API_KEY = Pattern.compile("AIza[0-9A-Za-z_-]{35}");
    private static final Pattern SECRET_URL_PARAMETER =
            Pattern.compile("(?i)([?&](?:key|access_token|api_key)=)[^&\\s\"'#]+");
    private static final Pattern BEARER_TOKEN = Pattern.compile("(?i)(bearer\\s+)[A-Za-z0-9._~+/=-]+");
    private static final Pattern KEY_HEADER = Pattern.compile("(?i)(x-goog-api-key[\"']?\\s*[:=]\\s*[\"']?)[^\\s\"',;}\\])]+");

    private LogRedaction() {
    }

    /** Remembers a secret (for example the configured API key) so it is removed wherever it appears. */
    static void registerSecret(String secret) {
        if (secret != null && secret.strip().length() >= MIN_SECRET_LENGTH) {
            SECRETS.add(secret.strip());
        }
    }

    public static String redact(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        String result = text;
        for (String secret : SECRETS) {
            result = result.replace(secret, REDACTED);
        }
        result = GOOGLE_API_KEY.matcher(result).replaceAll(REDACTED);
        result = SECRET_URL_PARAMETER.matcher(result).replaceAll("$1" + Matcher.quoteReplacement(REDACTED));
        result = BEARER_TOKEN.matcher(result).replaceAll("$1" + Matcher.quoteReplacement(REDACTED));
        result = KEY_HEADER.matcher(result).replaceAll("$1" + Matcher.quoteReplacement(REDACTED));
        return result;
    }

    /**
     * A one-line description of a failure for the log: each exception's class and redacted message,
     * following up to five causes, plus where the first one was thrown.
     */
    public static String describe(Throwable failure) {
        if (failure == null) {
            return "no exception";
        }
        StringBuilder text = new StringBuilder();
        Throwable current = failure;
        for (int depth = 0; current != null && depth < MAX_CAUSES; depth++) {
            if (depth > 0) {
                text.append(" <- caused by ");
            }
            text.append(current.getClass().getName());
            if (current.getMessage() != null) {
                text.append(": ").append(redact(current.getMessage()));
            }
            current = current.getCause() == current ? null : current.getCause();
        }
        StackTraceElement[] trace = failure.getStackTrace();
        if (trace.length > 0) {
            text.append(" at ").append(trace[0]);
        }
        return text.toString();
    }
}
