package com.YoutubeMcp.YoutubeMcp.similarvideo;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** SRS 3.1: every error carries a message a person can read and act on, and nothing internal. */
class ErrorMessageQualityTest {

    @ParameterizedTest
    @EnumSource(ErrorCode.class)
    void everyMessageIsAShortCompleteSentence(ErrorCode code) {
        String message = code.message();

        assertThat(message).isNotBlank();
        assertThat(message).endsWith(".");
        assertThat(Character.isUpperCase(message.charAt(0)) || message.startsWith("maxResults")).isTrue();
        assertThat(message.length()).isLessThanOrEqualTo(250);
    }

    @ParameterizedTest
    @EnumSource(ErrorCode.class)
    void noMessageLeaksInternalsOrTemplates(ErrorCode code) {
        assertThat(code.message())
                .doesNotContain("%s", "{}", "{0}", "null", "Exception", "java.", "stack", "x-goog-api-key", "AIza");
    }

    @Test
    void everyMessageIsDifferentSoUsersCanTellTheProblemsApart() {
        List<String> messages = Arrays.stream(ErrorCode.values()).map(ErrorCode::message).toList();

        assertThat(messages).doesNotHaveDuplicates();
    }

    @Test
    void problemsTheUserCanFixSayWhatToDo() {
        assertThat(ErrorCode.EMPTY_INPUT.message()).contains("URL or ID");
        assertThat(ErrorCode.INVALID_VIDEO_ID.message()).contains("11 characters");
        assertThat(ErrorCode.UNSUPPORTED_URL.message()).contains("youtube.com");
        assertThat(ErrorCode.INVALID_MAX_RESULTS.message()).contains("1 to 50");
    }

    @Test
    void temporaryProblemsSayToTryAgain() {
        for (ErrorCode code : List.of(ErrorCode.QUOTA_EXCEEDED, ErrorCode.QUOTA_BUDGET_EXCEEDED, ErrorCode.RATE_LIMITED,
                ErrorCode.UPSTREAM_UNAVAILABLE, ErrorCode.RESPONSE_TIMEOUT, ErrorCode.INTERNAL_ERROR)) {
            assertThat(code.message()).as(code.name()).containsIgnoringCase("try again");
        }
    }

    @Test
    void serverConfigurationProblemsPointToTheAdministrator() {
        for (ErrorCode code : List.of(ErrorCode.API_KEY_INVALID, ErrorCode.API_KEY_RESTRICTED,
                ErrorCode.API_NOT_ENABLED, ErrorCode.AUTHENTICATION_FAILED)) {
            assertThat(code.message()).as(code.name()).contains("administrator");
        }
    }
}
