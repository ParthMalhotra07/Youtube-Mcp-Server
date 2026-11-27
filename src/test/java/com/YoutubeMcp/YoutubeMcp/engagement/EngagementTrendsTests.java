package com.YoutubeMcp.YoutubeMcp.engagement;

import static com.YoutubeMcp.YoutubeMcp.engagement.EngagementTrends.DateBasis.PLAYLIST_ITEM_ADDED_AT;
import static com.YoutubeMcp.YoutubeMcp.engagement.EngagementTrends.DateBasis.VIDEO_PUBLISHED_AT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import com.YoutubeMcp.YoutubeMcp.engagement.EngagementTrends.DatedRecord;
import com.YoutubeMcp.YoutubeMcp.engagement.EngagementTrends.DayCount;
import com.YoutubeMcp.YoutubeMcp.engagement.EngagementTrends.Period;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class EngagementTrendsTests {

    private static final LocalDate FIRST = LocalDate.of(2026, 11, 1);
    private static final LocalDate SECOND = FIRST.plusDays(1);
    private static final LocalDate THIRD = SECOND.plusDays(1);
    private static final Period EARLIER = new Period(FIRST, FIRST);
    private static final Period LATER = new Period(SECOND, SECOND);

    @Test
    void groupsPublicationEventsByUtcDayAndCountsBothInclusivePeriods() {
        var records = List.of(
                new DatedRecord(Instant.parse("2026-11-03T00:00:00Z"), null),
                new DatedRecord(Instant.parse("2026-11-02T23:59:59Z"), null),
                new DatedRecord(Instant.parse("2026-11-01T00:00:00Z"), null),
                new DatedRecord(Instant.parse("2026-11-02T00:00:00Z"), null),
                new DatedRecord(null, Instant.parse("2026-11-02T00:00:00Z")));

        var report = EngagementTrends.compare(records, VIDEO_PUBLISHED_AT, EARLIER, LATER);

        assertThat(report.dateBasis()).isEqualTo(VIDEO_PUBLISHED_AT);
        assertThat(report.timeZone()).isEqualTo("UTC");
        assertThat(report.dailyCounts()).containsExactly(
                new DayCount(FIRST, 1), new DayCount(SECOND, 2), new DayCount(THIRD, 1));
        assertThat(report.earlier().period()).isEqualTo(EARLIER);
        assertThat(report.earlier().records()).isEqualTo(1);
        assertThat(report.later().records()).isEqualTo(2);
        assertThat(report.changeInRecordCount()).isEqualTo(1);
        assertThat(report.excludedUndatedRecords()).isEqualTo(1);
    }

    @Test
    void countsPlaylistAdditionsWithoutSubstitutingPublicationDates() {
        Instant published = Instant.parse("2026-11-01T00:00:00Z");
        Instant added = Instant.parse("2026-11-02T00:00:00Z");
        var records = List.of(new DatedRecord(published, added),
                new DatedRecord(published, added), new DatedRecord(published, null));

        var report = EngagementTrends.compare(records, PLAYLIST_ITEM_ADDED_AT, EARLIER, LATER);

        assertThat(report.dateBasis()).isEqualTo(PLAYLIST_ITEM_ADDED_AT);
        assertThat(report.dailyCounts()).containsExactly(new DayCount(SECOND, 2));
        assertThat(report.earlier().records()).isZero();
        assertThat(report.later().records()).isEqualTo(2);
        assertThat(report.excludedUndatedRecords()).isEqualTo(1);
    }

    @Test
    void returnsEmptyCountsForAnEmptySource() {
        var report = EngagementTrends.compare(List.of(), PLAYLIST_ITEM_ADDED_AT, EARLIER, LATER);

        assertThat(report.dailyCounts()).isEmpty();
        assertThat(report.earlier().records()).isZero();
        assertThat(report.later().records()).isZero();
        assertThat(report.changeInRecordCount()).isZero();
        assertThat(report.excludedUndatedRecords()).isZero();
    }

    @Test
    void rejectsReversedDatesAndOverlappingPeriods() {
        assertThatIllegalArgumentException().isThrownBy(() -> new Period(SECOND, FIRST));
        assertThatIllegalArgumentException().isThrownBy(() ->
                EngagementTrends.compare(List.of(), VIDEO_PUBLISHED_AT, new Period(FIRST, SECOND), LATER));
    }
}
