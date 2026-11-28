package com.YoutubeMcp.YoutubeMcp.playlist;

import static com.YoutubeMcp.YoutubeMcp.playlist.PlaylistProposals.Error.CONFIRMATION_REQUIRED;
import static com.YoutubeMcp.YoutubeMcp.playlist.PlaylistProposals.Error.EXPIRED;
import static com.YoutubeMcp.YoutubeMcp.playlist.PlaylistProposals.Error.STALE_PREVIEW;
import static com.YoutubeMcp.YoutubeMcp.playlist.PlaylistProposals.Error.UNKNOWN_OR_UNAUTHORISED;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.YoutubeMcp.YoutubeMcp.playlist.PlaylistPlanner.Candidate;
import com.YoutubeMcp.YoutubeMcp.playlist.PlaylistPlanner.Preview;
import com.YoutubeMcp.YoutubeMcp.playlist.PlaylistPlanner.Request;
import com.YoutubeMcp.YoutubeMcp.playlist.PlaylistProposals.Error;
import com.YoutubeMcp.YoutubeMcp.playlist.PlaylistProposals.Owner;
import com.YoutubeMcp.YoutubeMcp.playlist.PlaylistProposals.ProposalException;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.ObjectMapper;

class PlaylistProposalsTests {

    private static final Instant NOW = Instant.parse("2026-11-27T14:00:00Z");
    private static final Duration LIFETIME = Duration.ofMinutes(10);
    private static final Owner OWNER = new Owner("google-subject", "youtube-channel");
    private static final Owner OTHER = new Owner("other-google-subject", "youtube-channel");
    private static final Candidate FIRST = new Candidate("first", "Introduction", 40L, "en");
    private static final Candidate SECOND = new Candidate("second", "Examples", 35L, "en");

    private final PlaylistProposals proposals = new PlaylistProposals(Clock.fixed(NOW, ZoneOffset.UTC), LIFETIME);

    @Test
    void requiresConfirmationAndKeepsOneWriteStatePerPreview() {
        var original = preview(OWNER, FIRST, SECOND);
        var proposal = proposals.create(OWNER, original);
        var reference = proposal.reference();

        assertThat(proposals.read(OWNER, reference.proposalId())).isEqualTo(proposal);
        assertThat(proposal.expiresAt()).isEqualTo(NOW.plus(LIFETIME));
        expectError(CONFIRMATION_REQUIRED, () -> proposals.beginWrite(OWNER, reference));

        proposals.confirm(OWNER, reference);

        var progress = proposals.beginWrite(OWNER, reference);
        assertThat(proposals.beginWrite(OWNER, reference)).isSameAs(progress);
        assertThat(proposals.read(OWNER, reference.proposalId()).preview()).isEqualTo(original);
        expectError(PlaylistProposals.Error.WRITE_STARTED, () -> proposals.cancel(OWNER, reference));
    }

    @Test
    void invalidatesConfirmationWhenTheVideoOrderChanges() {
        var original = proposals.create(OWNER, preview(OWNER, FIRST, SECOND));
        proposals.confirm(OWNER, original.reference());
        var replacement = preview(OWNER, SECOND, FIRST);

        var revised = proposals.revise(OWNER, original.reference(), replacement);

        assertThat(revised.reference().proposalId()).isEqualTo(original.reference().proposalId());
        assertThat(revised.reference().revision()).isNotEqualTo(original.reference().revision());
        expectError(STALE_PREVIEW, () -> proposals.confirm(OWNER, original.reference()));
        expectError(STALE_PREVIEW, () -> proposals.beginWrite(OWNER, original.reference()));
        expectError(CONFIRMATION_REQUIRED, () -> proposals.beginWrite(OWNER, revised.reference()));
        proposals.confirm(OWNER, revised.reference());
        assertThat(proposals.beginWrite(OWNER, revised.reference()).addedCount()).isZero();
        assertThat(proposals.read(OWNER, revised.reference().proposalId()).preview()).isEqualTo(replacement);
    }

    @Test
    void bindsAccessAndApprovalToThePrincipalAndChannel() {
        var otherChannel = new Owner(OWNER.principalId(), "different-channel");
        var reference = proposals.create(OWNER, preview(OWNER, FIRST)).reference();

        expectError(UNKNOWN_OR_UNAUTHORISED, () -> proposals.read(OTHER, reference.proposalId()));
        expectError(UNKNOWN_OR_UNAUTHORISED, () -> proposals.confirm(OTHER, reference));
        expectError(UNKNOWN_OR_UNAUTHORISED, () -> proposals.cancel(otherChannel, reference));
        assertThatIllegalArgumentException().isThrownBy(() -> proposals.create(OWNER, preview(otherChannel, FIRST)));
    }

    @Test
    void rejectsConfirmedPreviewsAtTheExpiryBoundary() {
        Clock clock = mock(Clock.class);
        when(clock.instant()).thenReturn(NOW);
        var timedProposals = new PlaylistProposals(clock, LIFETIME);
        var reference = timedProposals.create(OWNER, preview(OWNER, FIRST)).reference();
        timedProposals.confirm(OWNER, reference);
        when(clock.instant()).thenReturn(NOW.plus(LIFETIME));

        expectError(EXPIRED, () -> timedProposals.beginWrite(OWNER, reference));
    }

    @Test
    void cancellationAndDisconnectRemoveApprovalsWithoutAffectingOtherPrincipals() {
        var cancelled = proposals.create(OWNER, preview(OWNER, FIRST)).reference();
        var disconnected = proposals.create(OWNER, preview(OWNER, SECOND)).reference();
        var unrelated = proposals.create(OTHER, preview(OTHER, FIRST)).reference();
        proposals.confirm(OWNER, cancelled);
        proposals.confirm(OWNER, disconnected);
        proposals.confirm(OTHER, unrelated);

        proposals.cancel(OWNER, cancelled);
        proposals.discardForPrincipal(OWNER.principalId());

        expectError(UNKNOWN_OR_UNAUTHORISED, () -> proposals.beginWrite(OWNER, cancelled));
        expectError(UNKNOWN_OR_UNAUTHORISED, () -> proposals.beginWrite(OWNER, disconnected));
        assertThat(proposals.beginWrite(OTHER, unrelated).addedCount()).isZero();
    }

    @Test
    void reloadsTheApprovedPreviewAndProgressAfterRestart(@TempDir Path dir) {
        var clock = Clock.fixed(NOW, ZoneOffset.UTC);
        var path = dir.resolve("proposals.json");
        var mapper = new ObjectMapper();
        var persistent = new PlaylistProposals(clock, LIFETIME, path, mapper);
        var created = persistent.create(OWNER, preview(OWNER, FIRST, SECOND));
        persistent.confirm(OWNER, created.reference());
        persistent.beginWrite(OWNER, created.reference());
        var progress = new PlaylistProposals.Progress(true, "PL_test", 1, true, false);
        persistent.saveProgress(OWNER, created.reference(), progress);

        var reopened = new PlaylistProposals(clock, LIFETIME, path, mapper);
        assertThat(reopened.read(OWNER, created.reference().proposalId())).isEqualTo(created);
        assertThat(reopened.approvedProgress(OWNER, created.reference())).isEqualTo(progress);
    }

    private static Preview preview(Owner owner, Candidate... videos) {
        return PlaylistPlanner.preview(new Request("Learning Java", owner.channelId(), "Java", 100L, 60L, "en"),
                List.of(videos));
    }

    private static void expectError(Error expected, ThrowingCallable action) {
        assertThatExceptionOfType(ProposalException.class).isThrownBy(action)
                .satisfies(exception -> assertThat(exception.error()).isEqualTo(expected));
    }
}
