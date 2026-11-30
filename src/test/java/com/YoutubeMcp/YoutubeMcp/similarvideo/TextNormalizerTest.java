package com.YoutubeMcp.YoutubeMcp.similarvideo;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class TextNormalizerTest {

    @Test
    void lowercasesAndSplitsOnPunctuation() {
        assertThat(TextNormalizer.tokenize("Cook, Pasta! (Easy) -- Recipe"))
                .containsExactly("cook", "pasta", "easy", "recipe");
    }

    @Test
    void normalizesFullWidthLettersToPlainOnes() {
        assertThat(TextNormalizer.tokenize("Ｐａｓｔａ")).containsExactly("pasta");
    }

    @Test
    void removesLinks() {
        assertThat(TextNormalizer.tokenize("Watch https://example.com/a?b=1 and http://x.org then www.foo.com now"))
                .containsExactly("watch");
    }

    @Test
    void hashtagsLoseTheirHashButKeepTheWord() {
        assertThat(TextNormalizer.tokenize("#yum #Pasta2024")).containsExactly("yum", "pasta2024");
    }

    @Test
    void dropsEnglishFillerWords() {
        assertThat(TextNormalizer.tokenize("How to cook the perfect pasta")).containsExactly("cook", "perfect", "pasta");
    }

    @Test
    void dropsSingleCharacterTokens() {
        assertThat(TextNormalizer.tokenize("a b c pasta x")).containsExactly("pasta");
    }

    @Test
    void keepsNumbersAndMixedTokens() {
        assertThat(TextNormalizer.tokenize("4K 2024 top10")).containsExactly("4k", "2024", "top10");
    }

    @Test
    void keepsRepeatedWordsSoCountsCanBeTaken() {
        assertThat(TextNormalizer.tokenize("pasta pasta Pasta")).containsExactly("pasta", "pasta", "pasta");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t\n", "!!! ??? ...", "the and of to a", "😀😀"})
    void textWithNoWordsGivesNoTokens(String text) {
        assertThat(TextNormalizer.tokenize(text)).isEmpty();
    }

    @Test
    void keepsHindiWordsWholeIncludingVowelSigns() {
        String pasta = "पास्ता";
        String recipe = "रेसिपी";

        assertThat(TextNormalizer.tokenize(pasta + " " + recipe)).containsExactly(pasta, recipe);
    }

    @Test
    void keepsThaiWordsWhole() {
        String word = "อาหาร";

        assertThat(TextNormalizer.tokenize(word)).containsExactly(word);
    }

    @Test
    void keepsChinesePhraseAsOneToken() {
        // No word segmentation: a run of Chinese characters stays one token (known limit).
        assertThat(TextNormalizer.tokenize("意大利面 食谱")).containsExactly("意大利面", "食谱");
    }

    @Test
    void keepsConjunctsThatContainAZeroWidthJoiner() {
        // Regression: ZWJ is part of real Hindi words. Splitting on it cut the word in two.
        String word = "क्‍षत्रिय"; // contains U+200D

        assertThat(TextNormalizer.tokenize(word)).containsExactly(word);
    }

    @Test
    void keepsPersianWordsThatContainAZeroWidthNonJoiner() {
        // Regression: ZWNJ is part of real Persian words (the sanitizer keeps it on purpose).
        String word = "می‌خواهم";

        assertThat(TextNormalizer.tokenize(word)).containsExactly(word);
    }

    @Test
    void emojiJoinSequencesDoNotCreateWords() {
        // man + ZWJ + laptop: only the joiner is left between two symbols, which is not a word
        assertThat(TextNormalizer.tokenize("👨‍💻 ‍‍")).isEmpty();
    }

    @Test
    void cutsVeryLongTextSoScoringStaysFast() {
        var tokens = TextNormalizer.tokenize("word ".repeat(1_000_000));

        assertThat(tokens).hasSize(TextNormalizer.MAX_INPUT_LENGTH / 5);
    }

    @Test
    void tokenizingTwiceGivesTheSameResult() {
        String text = "Easy Pasta Carbonara https://x.com #yum";

        assertThat(TextNormalizer.tokenize(text)).isEqualTo(TextNormalizer.tokenize(text));
    }
}
