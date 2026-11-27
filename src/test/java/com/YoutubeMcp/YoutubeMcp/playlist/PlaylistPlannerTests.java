package com.YoutubeMcp.YoutubeMcp.playlist;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.YoutubeMcp.YoutubeMcp.playlist.PlaylistPlanner.Candidate;
import com.YoutubeMcp.YoutubeMcp.playlist.PlaylistPlanner.PreviewVideo;
import com.YoutubeMcp.YoutubeMcp.playlist.PlaylistPlanner.Request;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class PlaylistPlannerTests {

    @Test
    void filtersByDurationAndLanguageWhileFillingInRankOrder() {
        var request = new Request("Java basics", "Example channel", "Java", 100L, 60L, " EN ");
        var preview = PlaylistPlanner.preview(request, List.of(
                new Candidate("long", "Over the per-video limit", 61L, "en"),
                new Candidate("no-duration", "Unknown duration", null, "en"),
                new Candidate("zero", "Unusable duration", 0L, "en"),
                new Candidate("no-language", "Unknown audio language", 25L, null),
                new Candidate("undefined", "Undefined audio language", 25L, "und"),
                new Candidate("wrong-language", "French audio", 25L, "fr"),
                new Candidate("first", "Introduction", 60L, "en-US"),
                new Candidate("first", "Duplicate introduction", 20L, "en-US"),
                new Candidate("overshoot", "Exceeds remaining time", 41L, "en"),
                new Candidate("second", "Java syntax", 40L, "en-GB")));

        assertThat(preview.request()).isEqualTo(request);
        assertThat(preview.request().preferredLanguage()).isEqualTo("en");
        assertThat(preview.videos()).containsExactly(
                new PreviewVideo("first", "Introduction", 60L, "en-us"),
                new PreviewVideo("second", "Java syntax", 40L, "en-gb"));
        assertThat(preview.totalDurationSeconds()).isEqualTo(100);
        assertThat(preview.shortfallSeconds()).isZero();
        assertThat(preview.candidatesWithUnknownDuration()).isEqualTo(2);
        assertThat(preview.candidatesWithUnknownAudioLanguage()).isEqualTo(2);
    }

    @Test
    void reportsShortfallWhenNoCandidateMatchesTheRequestedRegion() {
        var request = new Request("Java basics", "Example channel", "Java", 100L, 60L, "en-GB");
        var preview = PlaylistPlanner.preview(request, List.of(
                new Candidate("first", "US English audio", 60L, "en-US"),
                new Candidate("second", "English with no region", 40L, "en")));

        assertThat(preview.videos()).isEmpty();
        assertThat(preview.totalDurationSeconds()).isZero();
        assertThat(preview.shortfallSeconds()).isEqualTo(100);
    }

    @Test
    void allowsUnknownLanguageWithoutAPreferenceAndCopiesTheSelectedList() {
        var request = new Request("Java basics", "Example channel", "Java", 100L, 60L, null);
        var candidates = new ArrayList<>(List.of(new Candidate("first", "Introduction", 35L, "bad_tag")));

        var preview = PlaylistPlanner.preview(request, candidates);
        candidates.clear();

        assertThat(preview.videos()).containsExactly(new PreviewVideo("first", "Introduction", 35L, null));
        assertThat(preview.candidatesWithUnknownAudioLanguage()).isEqualTo(1);
        assertThat(preview.shortfallSeconds()).isEqualTo(65);
        assertThatThrownBy(() -> preview.videos().clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void rejectsInvalidConstraintsInsteadOfDroppingThem() {
        assertThatIllegalArgumentException().isThrownBy(
                () -> new Request("Java basics", "Example channel", " ", 100L, 60L, null));
        assertThatIllegalArgumentException().isThrownBy(
                () -> new Request("Java basics", "Example channel", "Java", 100L, 0L, null));
        assertThatIllegalArgumentException().isThrownBy(
                () -> new Request("Java basics", "Example channel", "Java", 100L, 60L, "en_US"));
    }
}
