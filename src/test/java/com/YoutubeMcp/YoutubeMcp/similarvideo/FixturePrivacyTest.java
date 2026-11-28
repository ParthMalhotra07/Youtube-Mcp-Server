package com.YoutubeMcp.YoutubeMcp.similarvideo;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * NFR-SEC06: test fixtures hold synthetic data only, never real user or account data. Every video id
 * is one of the made-up ids, every channel id says "synthetic", and no file contains anything shaped
 * like an email address, an OAuth access token or an API key.
 */
class FixturePrivacyTest {

    private static final Path FIXTURES = Path.of("src/test/resources/fixtures");
    private static final Set<String> SYNTHETIC_VIDEO_IDS = Set.of("abcdEFGhi12", "aaaaaaaaaaa", "bbbbbbbbbbb",
            "ccccccccccc", "ddddddddddd");
    private static final Map<String, Pattern> FORBIDDEN = Map.of(
            "email address", Pattern.compile("[\\w.+-]+@[\\w-]+\\.[\\w.]+"),
            "OAuth access token", Pattern.compile("ya29\\.[\\w-]+"),
            "Google API key", Pattern.compile("AI" + "za" + "[0-9A-Za-z_-]{35}"));

    private static List<Path> fixtureFiles() throws IOException {
        try (Stream<Path> files = Files.list(FIXTURES)) {
            return files.filter(file -> file.toString().endsWith(".json")).sorted().toList();
        }
    }

    private static void collect(JsonNode node, String name, List<String[]> values) {
        if (node.isObject()) {
            node.properties().forEach(entry -> collect(entry.getValue(), entry.getKey(), values));
        } else if (node.isArray()) {
            node.forEach(child -> collect(child, name, values));
        } else if (node.isString()) {
            values.add(new String[] {name, node.asString()});
        }
    }

    @Test
    void thereAreFixturesToCheck() throws IOException {
        assertThat(fixtureFiles()).hasSizeGreaterThanOrEqualTo(10);
    }

    @Test
    void noFixtureContainsAnEmailTokenOrKey() throws IOException {
        List<String> problems = new ArrayList<>();
        for (Path file : fixtureFiles()) {
            String text = Files.readString(file, StandardCharsets.UTF_8);
            FORBIDDEN.forEach((what, pattern) -> {
                if (pattern.matcher(text).find()) {
                    problems.add(file.getFileName() + " contains an " + what);
                }
            });
        }

        assertThat(problems).isEmpty();
    }

    @Test
    void everyVideoIdIsSyntheticAndEveryChannelIdSaysSo() throws IOException {
        JsonMapper json = JsonMapper.builder().build();
        List<String> problems = new ArrayList<>();
        for (Path file : fixtureFiles()) {
            List<String[]> values = new ArrayList<>();
            collect(json.readTree(Files.readString(file, StandardCharsets.UTF_8)), "", values);
            for (String[] value : values) {
                String field = value[0];
                String text = value[1];
                if ((field.equals("id") || field.equals("videoId")) && !SYNTHETIC_VIDEO_IDS.contains(text)) {
                    problems.add(file.getFileName() + ": video id " + text + " is not a known synthetic id");
                }
                if (field.equals("channelId") && !text.contains("synthetic")) {
                    problems.add(file.getFileName() + ": channel id " + text + " does not look synthetic");
                }
            }
        }

        assertThat(problems).isEmpty();
    }
}
