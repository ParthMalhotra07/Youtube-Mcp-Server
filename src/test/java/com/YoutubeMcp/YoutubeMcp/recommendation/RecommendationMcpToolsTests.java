package com.YoutubeMcp.YoutubeMcp.recommendation;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class RecommendationMcpToolsTests {
    private final YoutubeAccountReader reader = mock(YoutubeAccountReader.class);
    private final RecommendationMcpTools tools = new RecommendationMcpTools(reader);

    @Test
    void passesExcludedVideoIdsToRecommendationReader() {
        var response = new RecommendationResponse(List.of(), true, List.of(), 0, null);
        when(reader.recommend(any(), any(), any())).thenReturn(response);

        tools.personalisedVideoRecommendations("travel", 3, List.of("AAAAAAAAAAA"));

        verify(reader).recommend(eq(new RecommendationRequest(3, 50, 2)), eq("travel"), eq(Set.of("AAAAAAAAAAA")));
    }

    @Test
    void rejectsInvalidExcludedVideoIdsBeforeReadingAccountData() {
        assertThrows(IllegalArgumentException.class,
                () -> tools.personalisedVideoRecommendations(null, 5, List.of("not-a-video-id")));
        verifyNoInteractions(reader);
    }

    @Test
    void capsExcludedVideoIds() {
        var ids = java.util.Collections.nCopies(51, "AAAAAAAAAAA");

        assertThrows(IllegalArgumentException.class,
                () -> tools.personalisedVideoRecommendations(null, 5, ids));
        verifyNoInteractions(reader);
    }

    @Test
    void rejectsTopicsLongerThanYoutubeSearchLimit() {
        assertThrows(IllegalArgumentException.class,
                () -> tools.personalisedVideoRecommendations("x".repeat(501), 5, List.of()));
        verifyNoInteractions(reader);
    }

    @Test
    void rejectsTopicsWithoutSearchableTerms() {
        assertThrows(IllegalArgumentException.class,
                () -> tools.personalisedVideoRecommendations("and the", 5, List.of()));
        verifyNoInteractions(reader);
    }
}
