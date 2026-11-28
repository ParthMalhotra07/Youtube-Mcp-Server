package com.YoutubeMcp.YoutubeMcp.similarvideo;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Regression guard (Day 8): source and test files of this feature must not contain a literal shaped
 * like a Google API key. Even a made-up one trips the team's secret scan in CI (Gitleaks rule
 * {@code gcp-api-key}), which happened with two Day 7 tests. Build such values at runtime instead.
 */
class NoSecretLiteralsTest {

    /** {@code AIza} followed by 35 key characters, written in two parts so this file does not match itself. */
    private static final Pattern GOOGLE_KEY_SHAPE = Pattern.compile("AI" + "za" + "[0-9A-Za-z_-]{35}");

    private static final List<Path> ROOTS = List.of(
            Path.of("src/main/java/com/YoutubeMcp/YoutubeMcp/similarvideo"),
            Path.of("src/test/java/com/YoutubeMcp/YoutubeMcp/similarvideo"),
            Path.of("src/test/resources/fixtures"),
            Path.of("src/main/resources"));

    @Test
    void noSourceFileContainsAKeyShapedLiteral() {
        List<String> offenders = new ArrayList<>();
        for (Path root : ROOTS) {
            if (!Files.isDirectory(root)) {
                continue;
            }
            try (Stream<Path> files = Files.walk(root)) {
                files.filter(Files::isRegularFile).forEach(file -> {
                    List<String> lines = read(file);
                    for (int i = 0; i < lines.size(); i++) {
                        if (GOOGLE_KEY_SHAPE.matcher(lines.get(i)).find()) {
                            offenders.add(file + ":" + (i + 1));
                        }
                    }
                });
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }

        assertThat(offenders).as("files with a literal shaped like a Google API key").isEmpty();
    }

    @Test
    void theGuardRecognisesTheShape() {
        String sample = "AI" + "za" + "SyA1234567890abcdefghijklmnopqrstuv";

        assertThat(GOOGLE_KEY_SHAPE.matcher("x = \"" + sample + "\"").find()).isTrue();
        assertThat(GOOGLE_KEY_SHAPE.matcher("AIza-too-short").find()).isFalse();
    }

    private static List<String> read(Path file) {
        try {
            return Files.readAllLines(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            return List.of(); // binary or unreadable files cannot hold a source literal
        }
    }
}
