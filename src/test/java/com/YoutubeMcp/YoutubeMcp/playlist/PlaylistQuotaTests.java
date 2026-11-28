package com.YoutubeMcp.YoutubeMcp.playlist;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.YoutubeMcp.YoutubeMcp.playlist.PlaylistPlanner.Candidate;
import com.YoutubeMcp.YoutubeMcp.playlist.PlaylistPlanner.Request;
import com.YoutubeMcp.YoutubeMcp.playlist.PlaylistProposals.Owner;
import com.YoutubeMcp.YoutubeMcp.recommendation.DailyQuotaBudget;
import com.YoutubeMcp.YoutubeMcp.recommendation.GoogleYoutubeTokenSource;
import com.YoutubeMcp.YoutubeMcp.recommendation.RecommendationException;
import com.YoutubeMcp.YoutubeMcp.recommendation.YoutubeAccountReader;
import com.YoutubeMcp.YoutubeMcp.recommendation.YoutubeApi;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PlaylistQuotaTests {

    @Test
    void rejectsOverBudgetPreviewAndWriteBeforeAnyYoutubeCall(@TempDir Path directory) {
        var clock = Clock.systemUTC();
        var quota = new DailyQuotaBudget(1, directory.resolve("quota.properties"), clock);
        var api = mock(YoutubeApi.class);
        var tokens = mock(GoogleYoutubeTokenSource.class);
        var store = new PlaylistProposals(clock, Duration.ofMinutes(5));
        var workflow = new PlaylistWorkflow(api, tokens, quota, new YoutubeAccountReader(api, tokens, quota), store);
        var owner = new Owner("test-principal", "test-channel");
        when(tokens.principalName()).thenReturn(owner.principalId());
        when(tokens.accessFor(owner.principalId(), false)).thenReturn("synthetic-read-token");
        when(tokens.accessFor(owner.principalId(), true)).thenReturn("synthetic-write-token");
        var preview = PlaylistPlanner.preview(new Request("Title", owner.channelId(), "Topic", 100, 100, null),
                List.of(new Candidate("AAAAAAAAAAA", "Video", 60L, null)));
        var reference = store.create(owner, preview).reference();
        store.confirm(owner, reference);

        assertThatExceptionOfType(RecommendationException.class)
                .isThrownBy(() -> workflow.preview("Title", "Topic", 100, 100, null, List.of(), null))
                .satisfies(exception -> assertThat(exception.code())
                        .isEqualTo(RecommendationException.Code.QUOTA_EXCEEDED));
        assertThatExceptionOfType(RecommendationException.class).isThrownBy(() -> workflow.write(reference))
                .satisfies(exception -> assertThat(exception.code())
                        .isEqualTo(RecommendationException.Code.QUOTA_EXCEEDED));
        verifyNoInteractions(api);
    }
}
