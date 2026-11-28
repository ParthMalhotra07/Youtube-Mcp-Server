package com.YoutubeMcp.YoutubeMcp.recommendation;

import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RecommendationRankerTests {
    private final RecommendationRanker ranker = new RecommendationRanker();
    private final InterestProfile profile = new InterestProfile(Map.of("java", 2.0, "course", 1.0),
            Map.of("27", 1.0), Map.of("channel-favorite", 1.0), List.of(), true);

    @Test
    void ranksByTextCategoryAndChannelAndReturnsSignals() {
        var results = ranker.rank(profile, emptySources(), List.of(
                video("BBBBBBBBBBB", "Gardening course", "plants", null, "27", "other"),
                video("CCCCCCCCCCC", "Java", "", null, "27", "channel-favorite"),
                video("AAAAAAAAAAA", "Java course", "", List.of("java"), "27", "other")), 10);
        assertEquals("CCCCCCCCCCC", results.getFirst().videoId());
        assertEquals("https://www.youtube.com/watch?v=CCCCCCCCCCC", results.getFirst().url());
        assertTrue(results.getFirst().score() > results.get(1).score());
        assertTrue(results.getFirst().profileSignals().contains("term:java"));
        assertTrue(results.getFirst().profileSignals().contains("channel:channel-favorite"));
    }

    @Test
    void excludesLikedPlaylistAndDuplicateCandidates() {
        var account = new AccountSources(source(video("AAAAAAAAAAA", "Java", "", null, null, null)),
                new SourceData<>(SourceData.Status.EMPTY, List.of()),
                source(video("BBBBBBBBBBB", "Java", "", null, null, null)));
        var results = ranker.rank(profile, account, List.of(video("AAAAAAAAAAA", "Java", "", null, null, null),
                video("BBBBBBBBBBB", "Java", "", null, null, null), video("CCCCCCCCCCC", "Java", "", null, null, null),
                video("CCCCCCCCCCC", "Java", "", null, null, null)), 10);
        assertEquals(1, results.size());
        assertEquals("CCCCCCCCCCC", results.getFirst().videoId());
    }

    @Test
    void tieBreaksByVideoIdAndHonoursResultLimit() {
        var results = ranker.rank(profile, emptySources(), List.of(video("BBBBBBBBBBB", "Java", "", null, null, null),
                video("AAAAAAAAAAA", "Java", "", null, null, null), video("CCCCCCCCCCC", "Java", "", null, null, null)), 2);
        assertEquals(List.of("AAAAAAAAAAA", "BBBBBBBBBBB"), results.stream().map(VideoRecommendation::videoId).toList());
    }

    @Test
    void avoidsRepeatedChannelsAndExcludesPreviouslyShownVideos() {
        var candidates = List.of(
                video("AAAAAAAAAAA", "Java course", "", null, null, "channel-one"),
                video("BBBBBBBBBBB", "Java course", "", null, null, "channel-one"),
                video("CCCCCCCCCCC", "Java course", "", null, null, "channel-two"),
                video("DDDDDDDDDDD", "Java course", "", null, null, "channel-three"));

        var firstPage = ranker.rank(profile, emptySources(), candidates, 3);
        assertEquals(List.of("AAAAAAAAAAA", "CCCCCCCCCCC", "DDDDDDDDDDD"),
                firstPage.stream().map(VideoRecommendation::videoId).toList());

        var nextPage = ranker.rank(profile, emptySources(), candidates, 3, Set.of("AAAAAAAAAAA"));
        assertEquals(List.of("BBBBBBBBBBB", "CCCCCCCCCCC", "DDDDDDDDDDD"),
                nextPage.stream().map(VideoRecommendation::videoId).toList());
    }

    @Test
    void repeatsAChannelOnlyWhenNoAlternativeCanFillTheRequestedLimit() {
        var results = ranker.rank(profile, emptySources(), List.of(
                video("AAAAAAAAAAA", "Java course", "", null, null, "channel-one"),
                video("BBBBBBBBBBB", "Java course", "", null, null, "channel-one")), 2);

        assertEquals(List.of("AAAAAAAAAAA", "BBBBBBBBBBB"),
                results.stream().map(VideoRecommendation::videoId).toList());
    }

    @Test
    void includesAccountSourcesForMatchedSignals() {
        var account = new AccountSources(source(video("LIKEDVIDE01", "Java course", "", null, "27", "channel-a")),
                new SourceData<>(SourceData.Status.EMPTY, List.of()),
                new SourceData<>(SourceData.Status.EMPTY, List.of()));
        var profileFromAccount = new InterestProfileBuilder().build(account);
        var result = ranker.rank(profileFromAccount, account,
                List.of(video("CANDIDATE01", "Java course", "", null, "27", "other-channel")), 1);

        assertEquals(List.of("liked videos"), result.getFirst().profileSignalSources().get("term:java"));
        assertEquals(List.of("liked videos"), result.getFirst().profileSignalSources().get("category:27"));
    }

    @Test
    void topicFallbackCanRankResultsButDoesNotClaimPersonalisation() {
        var fallback = new InterestProfileBuilder().build(emptySources(), "Cooking recipes");
        var results = ranker.rank(fallback, emptySources(), List.of(video("AAAAAAAAAAA", "Cooking", "", null, null, null),
                video("BBBBBBBBBBB", "Physics", "", null, null, null)), 5);
        assertFalse(fallback.personalised());
        assertEquals(1, results.size());
        assertTrue(results.getFirst().profileSignals().contains("term:cooking"));
    }

    @Test
    void suppliedTopicFiltersUnrelatedCandidatesAndKeepsItsProvenance() {
        var account = new AccountSources(source(video("LIKEDVIDE01", "Hindi movie explained", "full story",
                List.of("movies"), "1", "movie-channel")),
                new SourceData<>(SourceData.Status.EMPTY, List.of()),
                new SourceData<>(SourceData.Status.EMPTY, List.of()));
        var profileFromAccount = new InterestProfileBuilder().build(account, "Java programming");
        var results = ranker.rank(profileFromAccount, account, List.of(
                video("AAAAAAAAAAA", "Java programming tutorial", "learn the language", null, "27", "code-channel"),
                video("BBBBBBBBBBB", "Hindi movie explained", "full story ending", List.of("movies"), "1", "movie-channel")),
                5, "Java programming", Set.of());

        assertTrue(profileFromAccount.personalised());
        assertEquals(List.of("AAAAAAAAAAA"), results.stream().map(VideoRecommendation::videoId).toList());
        assertTrue(results.getFirst().profileSignals().contains("topic:java"));
        assertEquals(List.of("supplied topic"), results.getFirst().profileSignalSources().get("topic:java"));
    }

    @Test
    void rejectsInvalidResultLimits() {
        assertThrows(IllegalArgumentException.class, () -> ranker.rank(profile, emptySources(), List.of(), 0));
        assertThrows(IllegalArgumentException.class, () -> ranker.rank(profile, emptySources(), List.of(), 51));
    }

    private static AccountSources emptySources() {
        return new AccountSources(new SourceData<>(SourceData.Status.EMPTY, List.of()),
                new SourceData<>(SourceData.Status.EMPTY, List.of()),
                new SourceData<>(SourceData.Status.EMPTY, List.of()));
    }

    private static SourceData<VideoMetadata> source(VideoMetadata video) {
        return new SourceData<>(SourceData.Status.AVAILABLE, List.of(video));
    }

    private static VideoMetadata video(String id, String title, String description, List<String> tags,
                                       String category, String channel) {
        return new VideoMetadata(id, title, description, tags, category, channel, "Channel", null, null);
    }
}
