package com.YoutubeMcp.YoutubeMcp.playlist;

import com.YoutubeMcp.YoutubeMcp.playlist.PlaylistPlanner.Preview;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import tools.jackson.databind.ObjectMapper;

/** Owner-bound playlist previews, approvals and write progress (FR-15 to FR-18). */
public final class PlaylistProposals {

    private final Clock clock;
    private final Duration lifetime;
    private final Path stateFile;
    private final ObjectMapper mapper;
    private Map<UUID, Entry> entries;

    public PlaylistProposals(Clock clock, Duration lifetime) {
        this(clock, lifetime, null, null);
    }

    public PlaylistProposals(Clock clock, Duration lifetime, Path stateFile, ObjectMapper mapper) {
        this.clock = Objects.requireNonNull(clock, "clock");
        this.lifetime = Objects.requireNonNull(lifetime, "lifetime");
        if (lifetime.isZero() || lifetime.isNegative()) {
            throw new IllegalArgumentException("Proposal lifetime must be positive");
        }
        this.stateFile = stateFile == null ? null : stateFile.toAbsolutePath().normalize();
        this.mapper = mapper;
        this.entries = load();
    }

    public synchronized Proposal create(Owner owner, Preview preview) {
        requireMatchingAccount(owner, preview);
        Instant now = clock.instant();
        var next = new HashMap<>(entries);
        next.values().removeIf(entry -> isExpired(entry, now));
        return store(next, UUID.randomUUID(), owner, preview, now);
    }

    public synchronized Proposal read(Owner owner, UUID proposalId) {
        return activeEntry(owner, proposalId, clock.instant()).proposal();
    }

    synchronized Owner ownerForPrincipal(String principalId, UUID proposalId) {
        requireIdentifier(principalId, "principalId");
        Objects.requireNonNull(proposalId, "proposalId");
        Entry entry = entries.get(proposalId);
        if (entry == null || !entry.owner().principalId().equals(principalId)) {
            throw new ProposalException(Error.UNKNOWN_OR_UNAUTHORISED);
        }
        return activeEntry(entry.owner(), proposalId, clock.instant()).owner();
    }

    public synchronized Proposal revise(Owner owner, Reference reference, Preview replacement) {
        Instant now = clock.instant();
        Entry entry = currentEntry(owner, reference, now);
        requirePending(entry);
        requireMatchingAccount(owner, replacement);
        if (entry.proposal().preview().equals(replacement)) {
            return entry.proposal();
        }
        return store(new HashMap<>(entries), reference.proposalId(), owner, replacement, now);
    }

    /** Call only from a trusted user confirmation handler after the user has reviewed this revision. */
    public synchronized void confirm(Owner owner, Reference reference) {
        Entry entry = currentEntry(owner, reference, clock.instant());
        requirePending(entry);
        save(reference.proposalId(), new Entry(entry.owner(), entry.proposal(), true, null));
    }

    public synchronized void cancel(Owner owner, Reference reference) {
        requirePending(currentEntry(owner, reference, clock.instant()));
        remove(reference.proposalId());
    }

    synchronized Progress approvedProgress(Owner owner, Reference reference) {
        Entry entry = currentEntry(owner, reference, clock.instant());
        if (!entry.confirmed()) {
            throw new ProposalException(Error.CONFIRMATION_REQUIRED);
        }
        return entry.progress();
    }

    /** Claims approval once while retaining enough state to resume without repeating a write. */
    synchronized Progress beginWrite(Owner owner, Reference reference) {
        Progress progress = approvedProgress(owner, reference);
        if (progress != null) {
            return progress;
        }
        progress = new Progress(false, null, 0, false, false);
        saveProgress(owner, reference, progress);
        return progress;
    }

    synchronized void saveProgress(Owner owner, Reference reference, Progress progress) {
        Entry entry = entries.get(reference.proposalId());
        if (entry == null || !entry.owner().equals(owner) || !entry.proposal().reference().equals(reference)
                || !entry.confirmed()) {
            throw new ProposalException(Error.UNKNOWN_OR_UNAUTHORISED);
        }
        save(reference.proposalId(), new Entry(owner, entry.proposal(), true, progress));
    }

    /** Removes proposals owned by the authenticated principal when their account disconnects. */
    public synchronized void discardForPrincipal(String principalId) {
        requireIdentifier(principalId, "principalId");
        var next = new HashMap<>(entries);
        if (next.values().removeIf(entry -> entry.owner().principalId().equals(principalId))) {
            persist(next);
        }
    }

    private static void requirePending(Entry entry) {
        if (entry.progress() != null) {
            throw new ProposalException(Error.WRITE_STARTED);
        }
    }

    private Proposal store(Map<UUID, Entry> next, UUID id, Owner owner, Preview preview, Instant now) {
        var proposal = new Proposal(new Reference(id, UUID.randomUUID()), preview, now.plus(lifetime));
        next.put(id, new Entry(owner, proposal, false, null));
        persist(next);
        return proposal;
    }

    private void save(UUID id, Entry entry) {
        var next = new HashMap<>(entries);
        next.put(id, entry);
        persist(next);
    }

    private void remove(UUID id) {
        var next = new HashMap<>(entries);
        next.remove(id);
        persist(next);
    }

    private Map<UUID, Entry> load() {
        var loaded = new HashMap<UUID, Entry>();
        if (stateFile == null || !Files.exists(stateFile)) {
            return loaded;
        }
        try {
            for (Entry entry : mapper.readValue(stateFile.toFile(), Entry[].class)) {
                loaded.put(entry.proposal().reference().proposalId(), entry);
            }
            return loaded;
        } catch (RuntimeException failure) {
            throw new ProposalException(Error.STORAGE_UNAVAILABLE);
        }
    }

    private void persist(Map<UUID, Entry> next) {
        if (stateFile != null) {
            try {
                Files.createDirectories(stateFile.getParent());
                Path temporary = Files.createTempFile(stateFile.getParent(), "playlist-state-", ".tmp");
                try {
                    mapper.writeValue(temporary.toFile(), next.values().toArray(Entry[]::new));
                    Files.move(temporary, stateFile, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } finally {
                    Files.deleteIfExists(temporary);
                }
            } catch (IOException | RuntimeException failure) {
                throw new ProposalException(Error.STORAGE_UNAVAILABLE);
            }
        }
        entries = next;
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
            remove(id);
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
        CONFIRMATION_REQUIRED,
        WRITE_STARTED,
        STORAGE_UNAVAILABLE
    }

    public static final class ProposalException extends IllegalStateException {
        private final Error error;

        private ProposalException(Error error) {
            super(switch (error) {
                case UNKNOWN_OR_UNAUTHORISED -> "The proposal does not exist or belongs to another account";
                case STALE_PREVIEW -> "The preview has changed. Review and confirm the current preview";
                case EXPIRED -> "The proposal has expired";
                case CONFIRMATION_REQUIRED -> "Explicit confirmation of the current preview is required";
                case WRITE_STARTED -> "Playlist creation has already started for this preview";
                case STORAGE_UNAVAILABLE -> "Local playlist proposal storage is unavailable";
            });
            this.error = error;
        }

        public Error error() {
            return error;
        }
    }

    record Progress(boolean createAttempted, String playlistId, int addedCount, boolean insertAttempted,
                    boolean complete) {
    }

    private record Entry(Owner owner, Proposal proposal, boolean confirmed, Progress progress) {
    }
}
