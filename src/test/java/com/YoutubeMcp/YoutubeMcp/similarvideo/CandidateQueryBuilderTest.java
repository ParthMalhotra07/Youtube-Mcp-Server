package com.YoutubeMcp.YoutubeMcp.similarvideo;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class CandidateQueryBuilderTest {

    private static VideoMetadata source(String title, List<String> tags) {
        return new VideoMetadata("abcdEFGhi12", title, "", tags, null, null, null, Instant.EPOCH, null, null);
    }

    @Test
    void usesTitleTermsThenTags() {
        String query = CandidateQueryBuilder.build(source("Cook Pasta Carbonara", List.of("italian", "dinner")));

        assertThat(query).isEqualTo("cook pasta carbonara italian dinner");
    }

    @Test
    void dropsStopWordsPunctuationAndShortWords() {
        String query = CandidateQueryBuilder.build(source("The Official How-To: Cook a Pasta!", List.of()));

        assertThat(query).isEqualTo("cook pasta");
    }

    @Test
    void takesAtMostFourTitleTerms() {
        String query = CandidateQueryBuilder.build(source("one1 two2 three3 four4 five5 six6", List.of()));

        assertThat(query).isEqualTo("one1 two2 three3 four4");
    }

    @Test
    void takesAtMostFiveTags() {
        String query = CandidateQueryBuilder.build(source("", List.of("t1", "t2", "t3", "t4", "t5", "t6", "t7")));

        assertThat(query).isEqualTo("t1 t2 t3 t4 t5");
    }

    @Test
    void tagAlreadyInTitleDoesNotUseUpTheTagLimit() {
        String query = CandidateQueryBuilder.build(source("Pasta", List.of("pasta", "a1", "b2", "c3", "d4", "e5")));

        assertThat(query).isEqualTo("pasta a1 b2 c3 d4 e5");
    }

    @Test
    void removesDuplicatesIgnoringCase() {
        String query = CandidateQueryBuilder.build(source("Pasta PASTA pasta", List.of("Pasta", " PASTA ")));

        assertThat(query).isEqualTo("pasta");
    }

    @Test
    void keepsHindiWordsWholeIncludingVowelSigns() {
        // Regression: vowel signs are combining marks, and splitting on them used to cut each word
        // into one-letter pieces that were then dropped, leaving an empty query.
        String pasta = "पास्ता";
        String recipe = "रेसिपी";

        String query = CandidateQueryBuilder.build(source(pasta + " " + recipe, List.of()));

        assertThat(query).isEqualTo(pasta + " " + recipe);
    }

    @Test
    void keepsThaiWordsWhole() {
        String word = "อาหาร"; // contains vowel marks

        assertThat(CandidateQueryBuilder.build(source(word, List.of()))).isEqualTo(word);
    }

    @Test
    void keepsChineseTitleTerms() {
        assertThat(CandidateQueryBuilder.build(source("意大利面 食谱", List.of())))
                .isEqualTo("意大利面 食谱");
    }

    @Test
    void emptyTitleAndNoTagsGivesEmptyQuery() {
        assertThat(CandidateQueryBuilder.build(source("", List.of()))).isEmpty();
    }

    @Test
    void multiWordTagsAreKeptWhole() {
        String query = CandidateQueryBuilder.build(source("", List.of("Italian Food")));

        assertThat(query).isEqualTo("italian food");
    }
}
