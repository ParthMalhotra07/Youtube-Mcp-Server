package com.YoutubeMcp.YoutubeMcp.similarvideo;

import static org.assertj.core.api.Assertions.assertThat;

import io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification;
import io.modelcontextprotocol.spec.McpSchema;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * NFR-SEC01 for feature 4.1: similar-video discovery needs only the server's API key, never a user's
 * Google sign-in, and no tool registered in the application (of any feature present) puts a key or
 * token in its response. Runs on the feature branch and after the merge.
 */
@SpringBootTest(properties = "youtube.api-key=api-key-only-synthetic-value")
@Import(FixtureYouTubeConfiguration.class)
class ApiKeyOnlyTest {

    private static final String API_KEY = "api-key-only-synthetic-value";

    @Autowired
    @Qualifier("toolSpecs")
    List<SyncToolSpecification> toolSpecs;

    private McpSchema.CallToolResult call(SyncToolSpecification tool, Map<String, Object> arguments) {
        return tool.callHandler().apply(null, McpSchema.CallToolRequest.builder(tool.tool().name()).arguments(arguments).build());
    }

    @Test
    void similarVideosWorkWithNoSignedInUserAtAll() {
        SecurityContextHolder.clearContext();
        SyncToolSpecification tool = toolSpecs.stream()
                .filter(spec -> spec.tool().name().equals("find_similar_videos")).findFirst().orElseThrow();

        McpSchema.CallToolResult result = call(tool, Map.of("videoUrlOrId", "abcdEFGhi12"));

        assertThat(result.isError()).isFalse();
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void theFeatureDependsOnNoSignInOrOAuthTypes() {
        List<String> securityTypes = new ArrayList<>();
        for (Class<?> type : List.of(SimilarVideosTool.class, SimilarVideoService.class, CandidateService.class,
                YouTubeApiProvider.class, SimilarVideoConfiguration.class, ApiKeyCredentials.class)) {
            Stream<Class<?>> parameters = Stream.concat(
                    Arrays.stream(type.getDeclaredConstructors()).map(Constructor::getParameterTypes).flatMap(Arrays::stream),
                    Arrays.stream(type.getDeclaredMethods()).map(Method::getParameterTypes).flatMap(Arrays::stream));
            parameters.filter(parameter -> parameter.getName().startsWith("org.springframework.security"))
                    .forEach(parameter -> securityTypes.add(type.getSimpleName() + " uses " + parameter.getName()));
        }

        assertThat(securityTypes).isEmpty();
    }

    @Test
    void noRegisteredToolPutsAKeyOrTokenInItsResponse() {
        List<String> responses = new ArrayList<>();
        for (SyncToolSpecification tool : toolSpecs) {
            Map<String, Object> arguments = tool.tool().name().equals("find_similar_videos")
                    ? Map.of("videoUrlOrId", "abcdEFGhi12") : Map.of();
            try {
                McpSchema.CallToolResult result = call(tool, arguments);
                responses.add(tool.tool().name() + ": " + result.content() + result.structuredContent());
            } catch (RuntimeException refused) {
                responses.add(tool.tool().name() + " refused: " + refused.getMessage());
            }
        }

        assertThat(responses).isNotEmpty().allSatisfy(response ->
                assertThat(response).doesNotContain(API_KEY, "ya29.", "Bearer ", "x-goog-api-key:"));
    }
}
