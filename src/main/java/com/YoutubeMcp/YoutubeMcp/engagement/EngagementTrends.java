package com.YoutubeMcp.YoutubeMcp.engagement;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.TreeMap;

/** Groups retrieved records by their explicit YouTube dates (FR-11 and FR-12). */
public final class EngagementTrends {

    private EngagementTrends() {
    }

    /**
     * Counts one event per input record using the selected date field. Daily counts
     * cover the full input, and the two periods use inclusive UTC dates.
     */
    public static Report compare(List<DatedRecord> records, DateBasis dateBasis,
                                 Period earlier, Period later) {
        Objects.requireNonNull(records, "records");
        Objects.requireNonNull(dateBasis, "dateBasis");
        Objects.requireNonNull(earlier, "earlier");
        Objects.requireNonNull(later, "later");
        if (!earlier.endInclusive().isBefore(later.startInclusive())) {
            throw new IllegalArgumentException("The earlier period must end before the later period starts");
        }

        NavigableMap<LocalDate, Long> countsByDate = new TreeMap<>();
        long excludedUndatedRecords = 0;
        for (DatedRecord record : records) {
            Instant timestamp = switch (dateBasis) {
                case VIDEO_PUBLISHED_AT -> record.videoPublishedAt();
                case PLAYLIST_ITEM_ADDED_AT -> record.playlistItemAddedAt();
            };
            if (timestamp == null) {
                excludedUndatedRecords++;
                continue;
            }
            LocalDate date = LocalDate.ofInstant(timestamp, ZoneOffset.UTC);
            countsByDate.merge(date, 1L, Long::sum);
        }

        List<DayCount> dailyCounts = countsByDate.entrySet().stream()
                .map(entry -> new DayCount(entry.getKey(), entry.getValue()))
                .toList();
        return new Report(dateBasis, "UTC", dailyCounts, count(countsByDate, earlier),
                count(countsByDate, later), excludedUndatedRecords);
    }

    private static PeriodCount count(NavigableMap<LocalDate, Long> counts, Period period) {
        long total = counts.subMap(period.startInclusive(), true, period.endInclusive(), true)
                .values().stream().mapToLong(Long::longValue).sum();
        return new PeriodCount(period, total);
    }

    public enum DateBasis {
        VIDEO_PUBLISHED_AT,
        PLAYLIST_ITEM_ADDED_AT
    }

    public record DatedRecord(Instant videoPublishedAt, Instant playlistItemAddedAt) {
    }

    public record Period(LocalDate startInclusive, LocalDate endInclusive) {
        public Period {
            Objects.requireNonNull(startInclusive, "startInclusive");
            Objects.requireNonNull(endInclusive, "endInclusive");
            if (endInclusive.isBefore(startInclusive)) {
                throw new IllegalArgumentException("A period cannot end before it starts");
            }
        }
    }

    public record DayCount(LocalDate date, long records) {
    }

    public record PeriodCount(Period period, long records) {
    }

    public record Report(DateBasis dateBasis, String timeZone, List<DayCount> dailyCounts,
                         PeriodCount earlier, PeriodCount later, long excludedUndatedRecords) {
        public Report {
            dailyCounts = List.copyOf(dailyCounts);
        }

        public long changeInRecordCount() {
            return later.records() - earlier.records();
        }
    }
}
