package com.YoutubeMcp.YoutubeMcp.similarvideo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;

import io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification;
import io.modelcontextprotocol.spec.McpSchema;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** NFR-SEC02: with the real application and logging, a failure carrying the key never puts it in the log. */
@SpringBootTest(properties = "youtube.api-key=LOGGING-TEST-KEY-123")
@ExtendWith(OutputCaptureExtension.class)
class ErrorLoggingTest {

    private static final String KEY = "LOGGING-TEST-KEY-123";
    // Built at runtime so the source never contains a literal shaped like a key (the team's secret scan
    // flags those). Same shape as a Google API key; not a real key.
    private static final String GOOGLE_LIKE_KEY = "AI" + "za" + "SyA1234567890abcdefghijklmnopqrstuv";

    @MockitoBean
    YouTubeProvider provider;

    @Autowired
    @Qualifier("toolSpecs")
    List<SyncToolSpecification> toolSpecs;

    @Test
    void anUnexpectedFailureIsLoggedWithEveryKeyRedacted(CapturedOutput output) {
        doThrow(new IllegalStateException("request https://x/videos?key=" + KEY + " with x-goog-api-key: " + KEY
                + " and " + GOOGLE_LIKE_KEY + " failed")).when(provider).getVideo("abcdEFGhi12");
        SyncToolSpecification tool = toolSpecs.stream()
                .filter(spec -> spec.tool().name().equals("find_similar_videos")).findFirst().orElseThrow();

        McpSchema.CallToolResult result = tool.callHandler().apply(null,
                McpSchema.CallToolRequest.builder("find_similar_videos").arguments(Map.of("videoUrlOrId", "abcdEFGhi12")).build());

        assertThat(result.isError()).isTrue();
        String errorLine = output.getAll().lines().filter(line -> line.contains("Unexpected failure"))
                .findFirst().orElseThrow(() -> new AssertionError("the failure was not logged"));
        assertThat(errorLine).contains("IllegalStateException").contains("<redacted>");
        assertThat(output.getAll()).doesNotContain(KEY).doesNotContain(GOOGLE_LIKE_KEY);
    }

    @Test
    void anExpectedFailureLogsOnlyItsCode(CapturedOutput output) {
        doThrow(new YouTubeApiException(ErrorCode.RATE_LIMITED)).when(provider).getVideo("abcdEFGhi12");
        SyncToolSpecification tool = toolSpecs.stream()
                .filter(spec -> spec.tool().name().equals("find_similar_videos")).findFirst().orElseThrow();

        tool.callHandler().apply(null,
                McpSchema.CallToolRequest.builder("find_similar_videos").arguments(Map.of("videoUrlOrId", "abcdEFGhi12")).build());

        assertThat(output.getAll()).contains("Similar-videos request failed: RATE_LIMITED").doesNotContain(KEY);
    }
}
