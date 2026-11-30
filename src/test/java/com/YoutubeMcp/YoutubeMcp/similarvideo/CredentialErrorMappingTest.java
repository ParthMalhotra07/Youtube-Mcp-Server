package com.YoutubeMcp.YoutubeMcp.similarvideo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.anything;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/**
 * How Google's credential errors are reported. Google puts the reason either in the classic
 * {@code error.errors[].reason} or in the newer {@code error.details[].reason} (ErrorInfo); both forms
 * are covered. Reason names come from Google's documentation and error samples.
 */
class CredentialErrorMappingTest {

    private static ErrorCode classify(HttpStatus status, String body) {
        RestClient.Builder builder = RestClient.builder().baseUrl(YouTubeApiProvider.BASE_URL);
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(anything()).andRespond(withStatus(status).contentType(MediaType.APPLICATION_JSON).body(body));
        Throwable thrown = catchThrowable(() -> new YouTubeApiProvider(builder.build()).getVideo("abcdEFGhi12"));
        assertThat(thrown).isInstanceOf(YouTubeApiException.class);
        return ((YouTubeApiException) thrown).errorCode();
    }

    private static String classic(HttpStatus status, String reason) {
        return "{\"error\":{\"code\":" + status.value() + ",\"errors\":[{\"reason\":\"" + reason + "\"}]}}";
    }

    private static String errorInfo(HttpStatus status, String reason) {
        return "{\"error\":{\"code\":" + status.value() + ",\"status\":\"PERMISSION_DENIED\",\"details\":[{\"@type\":"
                + "\"type.googleapis.com/google.rpc.ErrorInfo\",\"reason\":\"" + reason + "\"}]}}";
    }

    @ParameterizedTest
    @CsvSource({
            "BAD_REQUEST, keyInvalid, API_KEY_INVALID",
            "BAD_REQUEST, keyExpired, API_KEY_INVALID",
            "FORBIDDEN, ipRefererBlocked, API_KEY_RESTRICTED",
            "FORBIDDEN, accessNotConfigured, API_NOT_ENABLED",
            "UNAUTHORIZED, authError, AUTHENTICATION_FAILED",
            "FORBIDDEN, forbidden, ACCESS_DENIED",
            "FORBIDDEN, quotaExceeded, QUOTA_EXCEEDED"
    })
    void classicReasons(HttpStatus status, String reason, ErrorCode expected) {
        assertThat(classify(status, classic(status, reason))).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({
            "BAD_REQUEST, API_KEY_INVALID, API_KEY_INVALID",
            "BAD_REQUEST, API_KEY_EXPIRED, API_KEY_INVALID",
            "FORBIDDEN, API_KEY_SERVICE_BLOCKED, API_KEY_RESTRICTED",
            "FORBIDDEN, API_KEY_IP_ADDRESS_BLOCKED, API_KEY_RESTRICTED",
            "FORBIDDEN, API_KEY_HTTP_REFERRER_BLOCKED, API_KEY_RESTRICTED",
            "FORBIDDEN, API_KEY_ANDROID_APP_BLOCKED, API_KEY_RESTRICTED",
            "FORBIDDEN, API_KEY_IOS_APP_BLOCKED, API_KEY_RESTRICTED",
            "FORBIDDEN, SERVICE_DISABLED, API_NOT_ENABLED",
            "UNAUTHORIZED, ACCESS_TOKEN_EXPIRED, AUTHENTICATION_FAILED",
            "UNAUTHORIZED, CREDENTIALS_MISSING, AUTHENTICATION_FAILED"
    })
    void errorInfoReasons(HttpStatus status, String reason, ErrorCode expected) {
        assertThat(classify(status, errorInfo(status, reason))).isEqualTo(expected);
    }

    @Test
    void anyUnauthorizedResponseIsAnAuthenticationFailure() {
        assertThat(classify(HttpStatus.UNAUTHORIZED, "{}")).isEqualTo(ErrorCode.AUTHENTICATION_FAILED);
    }

    @Test
    void aPlainForbiddenWithoutAKnownReasonIsAccessDenied() {
        assertThat(classify(HttpStatus.FORBIDDEN, "{}")).isEqualTo(ErrorCode.ACCESS_DENIED);
    }

    @ParameterizedTest
    @EnumSource(value = ErrorCode.class, names = {"API_KEY_INVALID", "API_KEY_RESTRICTED", "API_NOT_ENABLED",
            "AUTHENTICATION_FAILED"})
    void credentialMessagesTellTheUserTheServerAdministratorMustAct(ErrorCode code) {
        assertThat(code.message()).contains("administrator").doesNotContain("AIza");
    }

    @Test
    void theInvalidKeyMessageNamesTheSettingButNeverAValue() {
        assertThat(ErrorCode.API_KEY_INVALID.message()).contains("YOUTUBE_API_KEY");
    }
}
