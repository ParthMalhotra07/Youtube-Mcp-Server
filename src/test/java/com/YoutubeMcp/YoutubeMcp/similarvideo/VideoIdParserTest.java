package com.YoutubeMcp.YoutubeMcp.similarvideo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class VideoIdParserTest {

    private static final String ID = "dQw4w9WgXcQ";

    @ParameterizedTest
    @ValueSource(strings = {
            "dQw4w9WgXcQ",
            "  dQw4w9WgXcQ  ",
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            "http://www.youtube.com/watch?v=dQw4w9WgXcQ",
            "https://youtube.com/watch?v=dQw4w9WgXcQ",
            "https://m.youtube.com/watch?v=dQw4w9WgXcQ",
            "https://music.youtube.com/watch?v=dQw4w9WgXcQ",
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ&t=30s",
            "https://www.youtube.com/watch?list=PL123&v=dQw4w9WgXcQ&index=2",
            "https://youtu.be/dQw4w9WgXcQ",
            "https://youtu.be/dQw4w9WgXcQ?t=30",
            "https://www.youtube.com/shorts/dQw4w9WgXcQ",
            "https://www.youtube.com/embed/dQw4w9WgXcQ",
            "https://www.youtube.com/live/dQw4w9WgXcQ?feature=share",
            "HTTPS://WWW.YOUTUBE.COM/watch?v=dQw4w9WgXcQ"
    })
    void extractsIdFromSupportedForms(String input) {
        assertThat(VideoIdParser.extract(input)).isEqualTo(ID);
    }

    @Test
    void acceptsIdsWithDashAndUnderscore() {
        assertThat(VideoIdParser.extract("a-b_c-d_e-f")).isEqualTo("a-b_c-d_e-f");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t\n"})
    void rejectsBlankInput(String input) {
        assertThatThrownBy(() -> VideoIdParser.extract(input))
                .isInstanceOf(InvalidVideoIdException.class)
                .extracting(e -> ((InvalidVideoIdException) e).errorCode())
                .isEqualTo(ErrorCode.EMPTY_INPUT);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            dQw4w9WgXc                                      | INVALID_VIDEO_ID
            dQw4w9WgXcQQ                                    | INVALID_VIDEO_ID
            dQw4w9Wg Xc                                     | INVALID_VIDEO_ID
            dQw4w9WgXc!                                     | INVALID_VIDEO_ID
            dQw4w9WgXcé                                | INVALID_VIDEO_ID
            аQw4w9WgXcQ                                | INVALID_VIDEO_ID
            https://www.youtube.com/watch                   | INVALID_VIDEO_ID
            https://www.youtube.com/watch?v=                | INVALID_VIDEO_ID
            https://www.youtube.com/watch?v=short           | INVALID_VIDEO_ID
            https://www.youtube.com/watch?x=dQw4w9WgXcQ     | INVALID_VIDEO_ID
            https://www.youtube.com/shorts/                 | INVALID_VIDEO_ID
            https://youtu.be/                               | INVALID_VIDEO_ID
            https://www.youtube.com/watch?v=dQw4w9WgXcQ%0A  | INVALID_VIDEO_ID
            javascript:alert(1)                             | UNSUPPORTED_URL
            ftp://www.youtube.com/watch?v=dQw4w9WgXcQ       | UNSUPPORTED_URL
            file:///etc/passwd                              | UNSUPPORTED_URL
            https://evil.com/watch?v=dQw4w9WgXcQ            | UNSUPPORTED_URL
            https://youtube.com.evil.com/watch?v=dQw4w9WgXcQ | UNSUPPORTED_URL
            https://youtube.com@evil.com/watch?v=dQw4w9WgXcQ | UNSUPPORTED_URL
            https://notyoutu.be/dQw4w9WgXcQ                 | UNSUPPORTED_URL
            https://www.youtube.com/watch?v=a b c           | UNSUPPORTED_URL
            www.youtube.com/watch?v=dQw4w9WgXcQ             | UNSUPPORTED_URL
            """)
    void rejectsInvalidInput(String input, ErrorCode expected) {
        assertThatThrownBy(() -> VideoIdParser.extract(input))
                .isInstanceOf(InvalidVideoIdException.class)
                .extracting(e -> ((InvalidVideoIdException) e).errorCode())
                .isEqualTo(expected);
    }

    @Test
    void rejectsOversizedInput() {
        String huge = "https://www.youtube.com/watch?v=" + ID + "&x=" + "a".repeat(VideoIdParser.MAX_INPUT_LENGTH);
        assertThatThrownBy(() -> VideoIdParser.extract(huge))
                .isInstanceOf(InvalidVideoIdException.class)
                .extracting(e -> ((InvalidVideoIdException) e).errorCode())
                .isEqualTo(ErrorCode.INPUT_TOO_LONG);
    }

    @Test
    void errorMessageNeverEchoesInput() {
        String secret = "https://evil.com/?token=SUPERSECRET";
        assertThatThrownBy(() -> VideoIdParser.extract(secret))
                .hasMessageNotContaining("SUPERSECRET")
                .hasMessageNotContaining("evil.com");
    }
}
