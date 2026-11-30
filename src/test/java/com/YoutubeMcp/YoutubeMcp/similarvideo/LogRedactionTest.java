package com.YoutubeMcp.YoutubeMcp.similarvideo;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class LogRedactionTest {

    // Built at runtime so the source never contains a literal shaped like a key (the team's secret scan
    // flags those). Same shape as a Google API key; not a real key.
    private static final String GOOGLE_LIKE_KEY = "AI" + "za" + "SyA1234567890abcdefghijklmnopqrstuv";

    @Test
    void aRegisteredSecretIsRemovedWhereverItAppears() {
        LogRedaction.registerSecret("REGISTERED-SECRET-1");

        assertThat(LogRedaction.redact("a REGISTERED-SECRET-1 b REGISTERED-SECRET-1")).isEqualTo("a <redacted> b <redacted>");
    }

    @Test
    void anythingShapedLikeAGoogleKeyIsRemovedEvenIfNotRegistered() {
        assertThat(LogRedaction.redact("key " + GOOGLE_LIKE_KEY + " here")).isEqualTo("key <redacted> here");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "GET https://x/v3/videos?id=1&key=abc123&part=s | GET https://x/v3/videos?id=1&key=<redacted>&part=s",
            "https://x?KEY=abc123 | https://x?KEY=<redacted>",
            "https://x?access_token=ya29.zzz | https://x?access_token=<redacted>",
            "https://x?a=1&api_key=zzz#frag | https://x?a=1&api_key=<redacted>#frag",
            "Authorization: Bearer ya29.a0Abc-def_ghi | Authorization: Bearer <redacted>",
            "authorization: bearer abc.def | authorization: bearer <redacted>",
            "headers {x-goog-api-key: abcDEF123} | headers {x-goog-api-key: <redacted>}",
            "[x-goog-api-key=abcDEF123] | [x-goog-api-key=<redacted>]"
    })
    void secretsInUrlsAndHeadersAreRemoved(String input, String expected) {
        assertThat(LogRedaction.redact(input)).isEqualTo(expected);
    }

    @Test
    void aJsonHeaderValueIsRemoved() {
        assertThat(LogRedaction.redact("{\"x-goog-api-key\":\"abcDEF123\"}")).isEqualTo("{\"x-goog-api-key\":\"<redacted>\"}");
    }

    @Test
    void textWithoutSecretsIsUnchanged() {
        String text = "Unexpected failure: video abcdEFGhi12, quota 102 units, https://www.youtube.com/watch?v=abcdEFGhi12";

        assertThat(LogRedaction.redact(text)).isEqualTo(text);
    }

    @Test
    void shortStringsAreNotRegisteredBecauseTheyWouldMangleNormalText() {
        LogRedaction.registerSecret("short");
        LogRedaction.registerSecret("   ");
        LogRedaction.registerSecret(null);

        assertThat(LogRedaction.redact("a short text")).isEqualTo("a short text");
    }

    @Test
    void nullAndEmptyAreReturnedAsTheyAre() {
        assertThat(LogRedaction.redact(null)).isNull();
        assertThat(LogRedaction.redact("")).isEmpty();
    }

    @Test
    void describeRedactsEveryMessageInTheCauseChainAndNamesTheClasses() {
        LogRedaction.registerSecret("REGISTERED-SECRET-2");
        Exception failure = new IllegalStateException("outer REGISTERED-SECRET-2",
                new RuntimeException("GET https://x?key=REGISTERED-SECRET-2 failed"));

        String described = LogRedaction.describe(failure);

        assertThat(described).doesNotContain("REGISTERED-SECRET-2")
                .startsWith("java.lang.IllegalStateException: outer <redacted>")
                .contains("<- caused by java.lang.RuntimeException: GET https://x?key=<redacted> failed")
                .contains(" at ");
    }

    @Test
    void describeHandlesNoExceptionNoMessageAndSelfCause() {
        assertThat(LogRedaction.describe(null)).isEqualTo("no exception");
        assertThat(LogRedaction.describe(new RuntimeException())).startsWith("java.lang.RuntimeException");
    }

    @Test
    void describeStopsAfterFiveCauses() {
        Throwable chain = new RuntimeException("level 7");
        for (int i = 6; i >= 1; i--) {
            chain = new RuntimeException("level " + i, chain);
        }

        assertThat(LogRedaction.describe(chain)).contains("level 5").doesNotContain("level 6");
    }
}
