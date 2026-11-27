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
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

class PlaylistProposalsTests {

    private static final Instant NOW = Instant.parse("2026-11-27T14:00:00Z");
    private static final Duration LIFETIME = Duration.ofMinutes(10);
    private static final Owner OWNER = new Owner("google-subject", "youtube-channel");
    private static final Owner OTHER = new Owner("other-google-subject", "youtube-channel");
    private static final Candidate FIRST = new Candidate("first", "Introduction", 40L, "en");
    private static final Candidate SECOND = new Candidate("second", "Examples", 35L, "en");

    private final PlaylistProposals proposals = new PlaylistProposals(Clock.fixed(NOW, ZoneOffset.UTC), LIFETIME);

    @Test
    void requiresConfirmationAndReturnsOnlyTheStoredSnapshotOnce() {
        var original = preview(OWNER, FIRST, SECOND);
        var proposal = proposals.create(OWNER, original);
        var reference = proposal.reference();

        assertThat(proposals.read(OWNER, reference.proposalId())).isEqualTo(proposal);
        assertThat(proposal.expiresAt()).isEqualTo(NOW.plus(LIFETIME));
        expectError(CONFIRMATION_REQUIRED, () -> proposals.claimConfirmed(OWNER, reference));

        proposals.confirm(OWNER, reference);

        assertThat(proposals.claimConfirmed(OWNER, reference)).isEqualTo(original);
        expectError(UNKNOWN_OR_UNAUTHORISED, () -> proposals.claimConfirmed(OWNER, reference));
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
        expectError(STALE_PREVIEW, () -> proposals.claimConfirmed(OWNER, original.reference()));
        expectError(CONFIRMATION_REQUIRED, () -> proposals.claimConfirmed(OWNER, revised.reference()));
        proposals.confirm(OWNER, revised.reference());
        assertThat(proposals.claimConfirmed(OWNER, revised.reference())).isEqualTo(replacement);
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

        expectError(EXPIRED, () -> timedProposals.claimConfirmed(OWNER, reference));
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

        expectError(UNKNOWN_OR_UNAUTHORISED, () -> proposals.claimConfirmed(OWNER, cancelled));
        expectError(UNKNOWN_OR_UNAUTHORISED, () -> proposals.claimConfirmed(OWNER, disconnected));
        assertThat(proposals.claimConfirmed(OTHER, unrelated)).isEqualTo(preview(OTHER, FIRST));
    }

    @Test
    void concurrentClaimsCanStartOnlyOneWrite() throws Exception {
        var reference = proposals.create(OWNER, preview(OWNER, FIRST)).reference();
        proposals.confirm(OWNER, reference);
        var start = new CountDownLatch(1);
        Callable<Boolean> claim = () -> {
            start.await();
            try {
                proposals.claimConfirmed(OWNER, reference);
                return true;
            } catch (ProposalException exception) {
                assertThat(exception.error()).isEqualTo(UNKNOWN_OR_UNAUTHORISED);
                return false;
            }
        };

        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(claim);
            var second = executor.submit(claim);
            start.countDown();
            assertThat(List.of(first.get(5, TimeUnit.SECONDS), second.get(5, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(true, false);
        }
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
