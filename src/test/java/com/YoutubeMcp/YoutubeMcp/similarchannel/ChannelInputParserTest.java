package com.YoutubeMcp.YoutubeMcp.similarchannel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ChannelInputParserTest {

    @Test
    void parsesBareChannelId() {
        var result = ChannelInputParser.parse("UCxxxxxxxxxxxxxxxxxxxxxx");
        assertThat(result).contains(new ChannelInputParser.ParsedInput.ById("UCxxxxxxxxxxxxxxxxxxxxxx"));
    }

    @Test
    void parsesHandleWithDotsAndUnderscores() {
        var result = ChannelInputParser.parse("@Some_Channel.01");
        assertThat(result).contains(new ChannelInputParser.ParsedInput.ByHandle("@Some_Channel.01"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "https://www.youtube.com/channel/UCxxxxxxxxxxxxxxxxxxxxxx",
            "https://youtube.com/channel/UCxxxxxxxxxxxxxxxxxxxxxx/videos",
            "https://m.youtube.com/channel/UCxxxxxxxxxxxxxxxxxxxxxx?si=abc"
    })
    void parsesCanonicalChannelUrls(String url) {
        var result = ChannelInputParser.parse(url);
        assertThat(result).contains(new ChannelInputParser.ParsedInput.ById("UCxxxxxxxxxxxxxxxxxxxxxx"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "https://www.youtube.com/@MyChannel",
            "https://youtube.com/@MyChannel/streams",
            "https://music.youtube.com/@MyChannel?feature=share"
    })
    void parsesHandleUrls(String url) {
        var result = ChannelInputParser.parse(url);
        assertThat(result).contains(new ChannelInputParser.ParsedInput.ByHandle("@MyChannel"));
    }

    @Test
    void parsesUsernameUrlsAndInternationalHandles() {
        assertThat(ChannelInputParser.parse("https://www.youtube.com/user/SomeUser/videos"))
                .contains(new ChannelInputParser.ParsedInput.ByUsername("SomeUser"));
        assertThat(ChannelInputParser.parse("https://www.youtube.com/@%E6%95%99%E5%AD%A6%E5%AE%A4"))
                .contains(new ChannelInputParser.ParsedInput.ByHandle("@教学室"));
    }

    @Test
    void emptyInputReturnsEmpty() {
        assertThat(ChannelInputParser.parse(null)).isEmpty();
        assertThat(ChannelInputParser.parse("")).isEmpty();
        assertThat(ChannelInputParser.parse("   ")).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "https://www.youtube.com/c/SomeChannel",
            "https://www.youtube.com/user/Bad%20Username",
            "https://www.youtube.com/CustomChannelName",
            "https://www.youtube.com/watch?v=abcdEFGhi12",
            "https://evil.com/channel/UCxxxxxxxxxxxxxxxxxxxxxx",
            "https://youtube.com@evil.com/channel/UCxxxxxxxxxxxxxxxxxxxxxx",
            "javascript:alert(1)"
    })
    void rejectsUnsupportedUrlsWithClearHandleOrCanonicalGuidance(String url) {
        assertThatThrownBy(() -> ChannelInputParser.parse(url))
                .isInstanceOf(ChannelInputException.class)
                .satisfies(e -> {
                    var ex = (ChannelInputException) e;
                    assertThat(ex.code()).isEqualTo(ChannelErrorCode.UNSUPPORTED_URL);
                    assertThat(ex.getMessage()).containsIgnoringCase("handle").contains("/channel/");
                });
    }

    @Test
    void rejectsInputTooLong() {
        String longInput = "a".repeat(ChannelInputParser.MAX_INPUT_LENGTH + 1);
        assertThatThrownBy(() -> ChannelInputParser.parse(longInput))
                .isInstanceOf(ChannelInputException.class)
                .satisfies(e -> assertThat(((ChannelInputException) e).code())
                        .isEqualTo(ChannelErrorCode.INPUT_TOO_LONG));
    }

    @Test
    void rejectsInvalidBareIdAndHandle() {
        assertThatThrownBy(() -> ChannelInputParser.parse("notAValidId"))
                .isInstanceOf(ChannelInputException.class)
                .satisfies(e -> assertThat(((ChannelInputException) e).code())
                        .isEqualTo(ChannelErrorCode.INVALID_CHANNEL_ID));

        assertThatThrownBy(() -> ChannelInputParser.parse("@"))
                .isInstanceOf(ChannelInputException.class)
                .satisfies(e -> assertThat(((ChannelInputException) e).code())
                        .isEqualTo(ChannelErrorCode.INVALID_HANDLE));
    }
}
