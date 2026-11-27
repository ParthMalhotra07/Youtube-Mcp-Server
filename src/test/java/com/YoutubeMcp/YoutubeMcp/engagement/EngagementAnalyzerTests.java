package com.YoutubeMcp.YoutubeMcp.engagement;

import static com.YoutubeMcp.YoutubeMcp.engagement.EngagementAnalyzer.DurationBand.FIVE_TO_UNDER_TWENTY_MINUTES;
import static com.YoutubeMcp.YoutubeMcp.engagement.EngagementAnalyzer.DurationBand.TWENTY_MINUTES_OR_MORE;
import static com.YoutubeMcp.YoutubeMcp.engagement.EngagementAnalyzer.DurationBand.UNDER_FIVE_MINUTES;
import static com.YoutubeMcp.YoutubeMcp.engagement.EngagementAnalyzer.DurationBand.UNKNOWN;
import static org.assertj.core.api.Assertions.assertThat;

import com.YoutubeMcp.YoutubeMcp.engagement.EngagementAnalyzer.Count;
import com.YoutubeMcp.YoutubeMcp.engagement.EngagementAnalyzer.Video;
import java.util.List;
import org.junit.jupiter.api.Test;

class EngagementAnalyzerTests {

    @Test
    void ranksKnownMetadataAndReportsMissingValuesAndDurationBoundaries() {
        var summary = EngagementAnalyzer.summarize(List.of(new Video("b", "10", 299L),
                new Video("a", "20", 300L), new Video("a", "20", 1199L),
                new Video("c", "10", 1200L), new Video(null, " ", null)));

        assertThat(summary.totalVideos()).isEqualTo(5);
        assertThat(summary.channels()).containsExactly(new Count("a", 2), new Count("b", 1), new Count("c", 1));
        assertThat(summary.categories()).containsExactly(new Count("10", 2), new Count("20", 2));
        assertThat(summary.durationDistribution()).hasSize(4)
                .containsEntry(UNDER_FIVE_MINUTES, 1L)
                .containsEntry(FIVE_TO_UNDER_TWENTY_MINUTES, 2L)
                .containsEntry(TWENTY_MINUTES_OR_MORE, 1L)
                .containsEntry(UNKNOWN, 1L);
        assertThat(summary.unknownChannels()).isEqualTo(1);
        assertThat(summary.unknownCategories()).isEqualTo(1);
    }
}
