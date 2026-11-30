package com.YoutubeMcp.YoutubeMcp.engagement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import com.YoutubeMcp.YoutubeMcp.engagement.EngagementAnalyzer.Count;
import com.YoutubeMcp.YoutubeMcp.engagement.EngagementAnalyzer.DurationBand;
import com.YoutubeMcp.YoutubeMcp.engagement.EngagementAnalyzer.Video;
import com.YoutubeMcp.YoutubeMcp.engagement.EngagementReport.Coverage;
import com.YoutubeMcp.YoutubeMcp.engagement.EngagementReport.Source;
import com.YoutubeMcp.YoutubeMcp.engagement.EngagementReport.VideoRecord;
import com.YoutubeMcp.YoutubeMcp.engagement.EngagementTrends.DayCount;
import com.YoutubeMcp.YoutubeMcp.engagement.EngagementTrends.Period;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class EngagementReportTests {

    private static final LocalDate FIRST_DAY = LocalDate.of(2026, 11, 1);
    private static final LocalDate SECOND_DAY = FIRST_DAY.plusDays(1);
    private static final Period EARLIER = new Period(FIRST_DAY, FIRST_DAY);
    private static final Period LATER = new Period(SECOND_DAY, SECOND_DAY);

    @Test
    void combinesAvailableMetadataForEachVideoAndKeepsEveryPlaylistAddition() {
        Instant publishedAt = Instant.parse("2026-11-01T03:00:00Z");
        Instant addedAt = Instant.parse("2026-11-02T09:00:00Z");
        var liked = new Source(Coverage.AVAILABLE, List.of(
                new VideoRecord("shared", new Video("channel", " ", null), null, null)));
        var playlists = new Source(Coverage.PARTIAL, List.of(
                new VideoRecord("shared", new Video(null, "28", 320L), publishedAt, addedAt),
                new VideoRecord("shared", new Video(null, "28", 320L), publishedAt, addedAt),
                new VideoRecord("undated", new Video("different-channel", "28", 100L), null, null)));

        var report = EngagementReport.analyze(liked, playlists, EARLIER, LATER);

        assertThat(report.likedVideosCoverage()).isEqualTo(Coverage.AVAILABLE);
        assertThat(report.playlistItemsCoverage()).isEqualTo(Coverage.PARTIAL);
        assertThat(report.summary().totalVideos()).isEqualTo(2);
        assertThat(report.summary().channels()).containsExactly(new Count("channel", 1),
                new Count("different-channel", 1));
        assertThat(report.summary().categories()).containsExactly(new Count("28", 2));
        assertThat(report.summary().durationDistribution()).containsEntry(DurationBand.FIVE_TO_UNDER_TWENTY_MINUTES, 1L)
                .containsEntry(DurationBand.UNKNOWN, 0L);
        assertThat(report.publications().dailyCounts()).containsExactly(new DayCount(FIRST_DAY, 1));
        assertThat(report.publications().excludedUndatedRecords()).isEqualTo(1);
        assertThat(report.playlistAdditions().dailyCounts()).containsExactly(new DayCount(SECOND_DAY, 2));
        assertThat(report.playlistAdditions().excludedUndatedRecords()).isEqualTo(1);
    }

    @Test
    void keepsAnEmptySourceDistinctFromAnInaccessibleSource() {
        var report = EngagementReport.analyze(new Source(Coverage.EMPTY, List.of()),
                new Source(Coverage.INACCESSIBLE, List.of()), EARLIER, LATER);

        assertThat(report.likedVideosCoverage()).isEqualTo(Coverage.EMPTY);
        assertThat(report.playlistItemsCoverage()).isEqualTo(Coverage.INACCESSIBLE);
        assertThat(report.summary().totalVideos()).isZero();
        assertThat(report.publications().dailyCounts()).isEmpty();
        assertThat(report.playlistAdditions().dailyCounts()).isEmpty();
    }

    @Test
    void rejectsContradictorySourceCoverage() {
        var record = new VideoRecord("example", new Video(null, null, null), null, null);
        assertThatIllegalArgumentException().isThrownBy(() -> new Source(Coverage.INACCESSIBLE, List.of(record)));
        assertThatIllegalArgumentException().isThrownBy(() -> new Source(Coverage.AVAILABLE, List.of()));
    }
}
