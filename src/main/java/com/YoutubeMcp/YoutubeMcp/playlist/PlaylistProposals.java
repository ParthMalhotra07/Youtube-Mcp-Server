package com.YoutubeMcp.YoutubeMcp.playlist;

import com.YoutubeMcp.YoutubeMcp.playlist.PlaylistPlanner.Preview;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** In-memory lifecycle for owner-bound playlist previews and approvals (FR-15 and FR-16). */
public final class PlaylistProposals {

    private final Clock clock;
    private final Duration lifetime;
    private final Map<UUID, Entry> entries = new HashMap<>();

    public PlaylistProposals(Clock clock, Duration lifetime) {
        this.clock = Objects.requireNonNull(clock, "clock");
        this.lifetime = Objects.requireNonNull(lifetime, "lifetime");
        if (lifetime.isZero() || lifetime.isNegative()) {
            throw new IllegalArgumentException("Proposal lifetime must be positive");
        }
    }

    public synchronized Proposal create(Owner owner, Preview preview) {
        requireMatchingAccount(owner, preview);
        Instant now = clock.instant();
        entries.values().removeIf(entry -> isExpired(entry, now));
        return store(UUID.randomUUID(), owner, preview, now);
    }

    public synchronized Proposal read(Owner owner, UUID proposalId) {
        return activeEntry(owner, proposalId, clock.instant()).proposal();
    }

    public synchronized Proposal revise(Owner owner, Reference reference, Preview replacement) {
        Instant now = clock.instant();
        Entry entry = currentEntry(owner, reference, now);
        requireMatchingAccount(owner, replacement);
        if (entry.proposal().preview().equals(replacement)) {
            return entry.proposal();
        }
        return store(reference.proposalId(), owner, replacement, now);
    }

    /** Call only from a trusted user confirmation handler after the user has reviewed this revision. */
    public synchronized void confirm(Owner owner, Reference reference) {
        Entry entry = currentEntry(owner, reference, clock.instant());
        entries.put(reference.proposalId(), new Entry(entry.owner(), entry.proposal(), true));
    }

    public synchronized void cancel(Owner owner, Reference reference) {
        currentEntry(owner, reference, clock.instant());
        entries.remove(reference.proposalId());
    }

    /** Atomically consumes approval and returns the server-held preview for starting one write operation. */
    public synchronized Preview claimConfirmed(Owner owner, Reference reference) {
        Entry entry = currentEntry(owner, reference, clock.instant());
        if (!entry.confirmed()) {
            throw new ProposalException(Error.CONFIRMATION_REQUIRED);
        }
        entries.remove(reference.proposalId());
        return entry.proposal().preview();
    }

    /** Removes proposals owned by the authenticated principal when their account disconnects. */
    public synchronized void discardForPrincipal(String principalId) {
        requireIdentifier(principalId, "principalId");
        entries.values().removeIf(entry -> entry.owner().principalId().equals(principalId));
    }

    private Proposal store(UUID id, Owner owner, Preview preview, Instant now) {
        var proposal = new Proposal(new Reference(id, UUID.randomUUID()), preview, now.plus(lifetime));
        entries.put(id, new Entry(owner, proposal, false));
        return proposal;
    }

    private Entry currentEntry(Owner owner, Reference reference, Instant now) {
        Objects.requireNonNull(reference, "reference");
        Entry entry = activeEntry(owner, reference.proposalId(), now);
        if (!entry.proposal().reference().equals(reference)) {
            throw new ProposalException(Error.STALE_PREVIEW);
        }
        return entry;
    }

    private Entry activeEntry(Owner owner, UUID id, Instant now) {
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(id, "proposalId");
        Entry entry = entries.get(id);
        if (entry == null || !entry.owner().equals(owner)) {
            throw new ProposalException(Error.UNKNOWN_OR_UNAUTHORISED);
        }
        if (isExpired(entry, now)) {
            entries.remove(id);
            throw new ProposalException(Error.EXPIRED);
        }
        return entry;
    }

    private static boolean isExpired(Entry entry, Instant now) {
        return !now.isBefore(entry.proposal().expiresAt());
    }

    private static void requireMatchingAccount(Owner owner, Preview preview) {
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(preview, "preview");
        if (!owner.channelId().equals(preview.request().targetAccount())) {
            throw new IllegalArgumentException("Preview target must match the connected YouTube channel ID");
        }
    }

    private static void requireIdentifier(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " is required");
        }
    }

    /** These identifiers must come from the authenticated account context. */
    public record Owner(String principalId, String channelId) {
        public Owner {
            requireIdentifier(principalId, "principalId");
            requireIdentifier(channelId, "channelId");
        }
    }

    public record Reference(UUID proposalId, UUID revision) {
        public Reference {
            Objects.requireNonNull(proposalId, "proposalId");
            Objects.requireNonNull(revision, "revision");
        }
    }

    public record Proposal(Reference reference, Preview preview, Instant expiresAt) {
    }

    public enum Error {
        UNKNOWN_OR_UNAUTHORISED,
        STALE_PREVIEW,
        EXPIRED,
        CONFIRMATION_REQUIRED
    }

    public static final class ProposalException extends IllegalStateException {
        private final Error error;

        private ProposalException(Error error) {
            super(switch (error) {
                case UNKNOWN_OR_UNAUTHORISED -> "The proposal does not exist or belongs to another account";
                case STALE_PREVIEW -> "The preview has changed. Review and confirm the current preview";
                case EXPIRED -> "The proposal has expired";
                case CONFIRMATION_REQUIRED -> "Explicit confirmation of the current preview is required";
            });
            this.error = error;
        }

        public Error error() {
            return error;
        }
    }

    private record Entry(Owner owner, Proposal proposal, boolean confirmed) {
    }
}
