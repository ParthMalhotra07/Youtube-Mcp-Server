package com.YoutubeMcp.YoutubeMcp.similarvideo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class DocumentTermsTest {

    private static VideoMetadata video(String title, String description, List<String> tags) {
        return new VideoMetadata("abcdEFGhi12", title, description, tags, null, null, null, Instant.EPOCH, null, null);
    }

    @Test
    void titleWordsCountThreeTagWordsTwoDescriptionWordsOne() {
        var terms = DocumentTerms.weightedTerms(video("alpha", "gamma", List.of("beta")));

        assertThat(terms).containsEntry("alpha", 3.0).containsEntry("beta", 2.0).containsEntry("gamma", 1.0);
    }

    @Test
    void weightsAddUpAcrossFields() {
        // pasta: 2 in title (3 each) + 1 in a tag (2) + 1 in the description (1) = 9
        var terms = DocumentTerms.weightedTerms(video("Pasta Pasta", "pasta", List.of("pasta recipe")));

        assertThat(terms).containsEntry("pasta", 9.0).containsEntry("recipe", 2.0).hasSize(2);
    }

    @Test
    void everyWordOfAMultiWordTagCounts() {
        var terms = DocumentTerms.weightedTerms(video("", "", List.of("italian food")));

        assertThat(terms).containsEntry("italian", 2.0).containsEntry("food", 2.0);
    }

    @Test
    void sameWordInTwoTagsCountsTwice() {
        var terms = DocumentTerms.weightedTerms(video("", "", List.of("pasta", "pasta dinner")));

        assertThat(terms).containsEntry("pasta", 4.0).containsEntry("dinner", 2.0);
    }

    @Test
    void fillerWordsAreNotCounted() {
        assertThat(DocumentTerms.weightedTerms(video("the and of", "to a", List.of("the")))).isEmpty();
    }

    @Test
    void missingFieldsContributeNothing() {
        assertThat(DocumentTerms.weightedTerms(video(null, null, null))).isEmpty();
        assertThat(DocumentTerms.weightedTerms(video("", "", List.of()))).isEmpty();
    }

    @Test
    void nullAndBlankTagsAreSkipped() {
        List<String> tags = new ArrayList<>();
        tags.add(null);
        tags.add("");
        tags.add("pasta");

        assertThat(DocumentTerms.weightedTerms(video("", "", tags))).containsOnlyKeys("pasta");
    }

    @Test
    void aNullVideoIsAProgrammingError() {
        assertThatThrownBy(() -> DocumentTerms.weightedTerms(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("video");
    }
}
