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
    void takesAtMostEightTerms() {
        String query = CandidateQueryBuilder.build(
                source("one1 two2 three3 four4 five5 six6 seven7 eight8 nine9 ten10", List.of()));

        assertThat(query).isEqualTo("one1 two2 three3 four4 five5 six6 seven7 eight8");
    }

    @Test
    void takesAtMostEightTagTermsWhenThereIsNoTitle() {
        String query = CandidateQueryBuilder.build(
                source("", List.of("t1", "t2", "t3", "t4", "t5", "t6", "t7", "t8", "t9")));

        assertThat(query).isEqualTo("t1 t2 t3 t4 t5 t6 t7 t8");
    }

    @Test
    void ranksTermsByTfIdfWeight() {
        String query = CandidateQueryBuilder.build(source("Easy Dinner Carbonara", List.of("carbonara", "pasta")));

        assertThat(query).isEqualTo("carbonara easy dinner pasta");
    }

    @Test
    void titleWordsOutrankTagWordsWhenTheLimitIsReached() {
        String query = CandidateQueryBuilder.build(source("aa1 bb2 cc3 dd4 ee5 ff6 gg7",
                List.of("t1", "t2", "t3")));

        assertThat(query).isEqualTo("aa1 bb2 cc3 dd4 ee5 ff6 gg7 t1");
    }

    @Test
    void theDescriptionIsNotSearched() {
        var video = new VideoMetadata("abcdEFGhi12", "Pasta", "subscribe giveaway sponsor", List.of(), null, null,
                null, Instant.EPOCH, null, null);

        assertThat(CandidateQueryBuilder.build(video)).isEqualTo("pasta");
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
    void keepsPersianTitleWordsWholeAcrossAZeroWidthNonJoiner() {
        // Regression (Day 8): the query builder had its own word splitter that cut words at U+200C,
        // the same defect the tokenizer had on Day 4. It now uses the shared tokenizer.
        String word = "می‌خواهم";

        assertThat(CandidateQueryBuilder.build(source(word, List.of()))).isEqualTo(word);
    }

    @Test
    void keepsHindiConjunctsWithAZeroWidthJoinerWhole() {
        String word = "क्‍षत्रिय";

        assertThat(CandidateQueryBuilder.build(source(word, List.of()))).isEqualTo(word);
    }

    @Test
    void linksInTheTitleDoNotBecomeSearchTerms() {
        assertThat(CandidateQueryBuilder.build(source("Pasta https://example.com/x?y=1 www.foo.com", List.of())))
                .isEqualTo("pasta");
    }

    @Test
    void fullWidthTitleLettersAreSearchedAsPlainLetters() {
        assertThat(CandidateQueryBuilder.build(source("Ｐａｓｔａ", List.of()))).isEqualTo("pasta");
    }

    @Test
    void fullWidthTagsAreNormalisedToo() {
        assertThat(CandidateQueryBuilder.build(source("", List.of("Ｐａｓｔａ")))).isEqualTo("pasta");
    }

    @Test
    void searchAndScoringAgreeOnTitleWords() {
        String title = "The Official Easy Pasta Video: Carbonara!";

        List<String> scoringWords = TextNormalizer.tokenize(title);
        String query = CandidateQueryBuilder.build(source(title, List.of()));

        assertThat(scoringWords).containsSubsequence(List.of(query.split(" ")));
    }

    @Test
    void emptyTitleAndNoTagsGivesEmptyQuery() {
        assertThat(CandidateQueryBuilder.build(source("", List.of()))).isEmpty();
    }

    @Test
    void multiWordTagsContributeEachWord() {
        String query = CandidateQueryBuilder.build(source("", List.of("Italian Food")));

        assertThat(query).isEqualTo("italian food");
    }
}
