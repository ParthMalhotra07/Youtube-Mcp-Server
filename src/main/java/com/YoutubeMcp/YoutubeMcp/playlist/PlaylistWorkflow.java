package com.YoutubeMcp.YoutubeMcp.playlist;

import com.YoutubeMcp.YoutubeMcp.WorkflowLimits;
import com.YoutubeMcp.YoutubeMcp.playlist.PlaylistPlanner.Candidate;
import com.YoutubeMcp.YoutubeMcp.playlist.PlaylistPlanner.Preview;
import com.YoutubeMcp.YoutubeMcp.playlist.PlaylistPlanner.Request;
import com.YoutubeMcp.YoutubeMcp.playlist.PlaylistProposals.Owner;
import com.YoutubeMcp.YoutubeMcp.playlist.PlaylistProposals.Progress;
import com.YoutubeMcp.YoutubeMcp.playlist.PlaylistProposals.Proposal;
import com.YoutubeMcp.YoutubeMcp.playlist.PlaylistProposals.Reference;
import com.YoutubeMcp.YoutubeMcp.recommendation.DailyQuotaBudget;
import com.YoutubeMcp.YoutubeMcp.recommendation.GoogleYoutubeTokenSource;
import com.YoutubeMcp.YoutubeMcp.recommendation.RecommendationException;
import com.YoutubeMcp.YoutubeMcp.recommendation.RecommendationException.Code;
import com.YoutubeMcp.YoutubeMcp.recommendation.YoutubeAccountReader;
import com.YoutubeMcp.YoutubeMcp.recommendation.YoutubeApi;
import com.YoutubeMcp.YoutubeMcp.similarvideo.QuotaEstimator;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

@Service
@Profile("youtube")
public class PlaylistWorkflow {
    private static final int WRITE_COST = 50;

    private final YoutubeApi api;
    private final GoogleYoutubeTokenSource tokens;
    private final DailyQuotaBudget quota;
    private final YoutubeAccountReader reader;
    private final PlaylistProposals proposals;
    private final WorkflowLimits limits;

    public PlaylistWorkflow(YoutubeApi api, GoogleYoutubeTokenSource tokens, DailyQuotaBudget quota,
                            YoutubeAccountReader reader, PlaylistProposals proposals) {
        this(api, tokens, quota, reader, proposals, WorkflowLimits.DEFAULT);
    }

    @Autowired
    public PlaylistWorkflow(YoutubeApi api, GoogleYoutubeTokenSource tokens, DailyQuotaBudget quota,
                            YoutubeAccountReader reader, PlaylistProposals proposals, WorkflowLimits limits) {
        this.api = api;
        this.tokens = tokens;
        this.quota = quota;
        this.reader = reader;
        this.proposals = proposals;
        this.limits = limits;
    }

    public Proposal preview(String title, String topic, long targetSeconds, long maxVideoSeconds, String preferredLanguage,
                            List<String> candidateIds, Reference replaces) {
        String principal = tokens.principalName();
        var constraints = new Request(title, principal, topic, targetSeconds, maxVideoSeconds, preferredLanguage);
        if (constraints.title().length() > 150) {
            throw new IllegalArgumentException("The playlist title must be at most 150 characters");
        }
        if (constraints.topic().length() > 500) {
            throw new IllegalArgumentException("The search topic must be at most 500 characters");
        }
        List<String> ids = validatedIds(candidateIds);
        Owner previousOwner = replaces == null ? null : proposals.ownerForPrincipal(principal, replaces.proposalId());
        String token = tokens.accessFor(principal, false);
        // Keep the shared ledger's conservative 100-unit estimate for each search page.
        int searchCost = ids.isEmpty() ? limits.maxPages() * QuotaEstimator.SEARCH_LIST_COST : 0;
        try (var reservation = quota.reserveWorkflow(2 + searchCost)) {
            var owner = new Owner(principal, channelId(token, reservation));
            if (previousOwner != null && !previousOwner.equals(owner)) {
                throw new IllegalArgumentException("Reconnect the YouTube channel that owns the preview");
            }
            var request = new Request(constraints.title(), owner.channelId(), constraints.topic(),
                    constraints.targetDurationSeconds(), constraints.maxVideoDurationSeconds(), constraints.preferredLanguage());
            var candidates = reader.playlistCandidates(request.topic(), ids, token, reservation).stream()
                    .filter(video -> video.title() != null && !video.title().isBlank())
                    .map(video -> new Candidate(video.videoId(), video.title(), video.durationSeconds(), video.language()))
                    .toList();
            Preview preview = PlaylistPlanner.preview(request, candidates);
            return replaces == null ? proposals.create(owner, preview) : proposals.revise(owner, replaces, preview);
        }
    }

    public Proposal read(String principal, UUID proposalId) {
        return proposals.read(proposals.ownerForPrincipal(principal, proposalId), proposalId);
    }

    public synchronized void disconnect(String principal) {
        proposals.discardForPrincipal(principal);
    }

    public void respond(String principal, Reference reference, boolean approved) {
        Owner owner = proposals.ownerForPrincipal(principal, reference.proposalId());
        if (approved) {
            proposals.confirm(owner, reference);
        } else {
            proposals.cancel(owner, reference);
        }
    }

    /** Serializes writes for this local server so concurrent calls cannot duplicate a mutation. */
    public synchronized Outcome write(Reference reference) {
        String principal = tokens.principalName();
        Owner owner = proposals.ownerForPrincipal(principal, reference.proposalId());
        Preview preview = proposals.read(owner, reference.proposalId()).preview();
        Progress previous = proposals.approvedProgress(owner, reference);
        if (previous != null && previous.complete()) {
            return outcome(preview, previous, "COMPLETE", null, null);
        }
        if (preview.videos().isEmpty()) {
            throw new IllegalArgumentException("The preview has no qualifying videos");
        }

        String token;
        DailyQuotaBudget.WorkflowReservation reservation = null;
        try {
            token = tokens.accessFor(principal, true);
            int reconcileCalls = previous != null && previous.createAttempted() ? 2 * limits.maxPages() : 0;
            int createCost = previous == null || !previous.createAttempted() ? WRITE_COST : 0;
            int alreadyAdded = previous == null ? 0 : previous.addedCount();
            int insertCost = WRITE_COST * (preview.videos().size() - alreadyAdded);
            reservation = quota.reserveWorkflow(1 + reconcileCalls + createCost + insertCost);
            if (!owner.channelId().equals(channelId(token, reservation))) {
                throw new RecommendationException(Code.AUTH_REQUIRED);
            }
        } catch (RecommendationException failure) {
            if (reservation != null) reservation.close();
            if (previous == null) throw failure;
            return outcome(preview, previous, previous.playlistId() == null ? "FAILED" : "PARTIAL",
                    "PREFLIGHT", failure.code().name(), failure.getMessage(), null);
        } catch (RuntimeException failure) {
            if (reservation != null) reservation.close();
            throw failure;
        }

        Progress progress;
        try {
            progress = proposals.beginWrite(owner, reference);
        } catch (RuntimeException failure) {
            reservation.close();
            throw failure;
        }
        String stage = "CREATE_PLAYLIST";
        boolean inserting = false;
        try (var activeReservation = reservation) {
            if (progress.playlistId() == null && progress.createAttempted()) {
                stage = "RECONCILE_PLAYLIST";
                String id = findCreatedPlaylist(reference, token, reservation);
                if (id == null) {
                    return outcome(preview, progress, "RECONCILIATION_REQUIRED", stage,
                            "The previous create may have succeeded. Check YouTube or retry reconciliation later.");
                }
                progress = new Progress(true, id, 0, false, false);
                proposals.saveProgress(owner, reference, progress);
            }
            if (progress.playlistId() == null) {
                progress = new Progress(true, null, 0, false, false);
                proposals.saveProgress(owner, reference, progress);
                String id = createPlaylist(preview, reference, token, reservation);
                progress = new Progress(true, id, 0, false, false);
                proposals.saveProgress(owner, reference, progress);
            }

            if (previous != null && previous.createAttempted()) {
                stage = "RECONCILE_ITEMS";
                int actualCount = verifyPrefix(preview, progress.playlistId(), token, reservation);
                if (actualCount < progress.addedCount()) {
                    return outcome(preview, progress, "RECONCILIATION_REQUIRED", stage,
                            "The current playlist is not an intact prefix of the recorded writes. Check it in YouTube.");
                }
                if (progress.insertAttempted() && actualCount == progress.addedCount()) {
                    return outcome(preview, progress, "RECONCILIATION_REQUIRED", stage, null,
                            "The previous insert is unverified. Check YouTube or retry reconciliation later.",
                            "UNVERIFIED");
                }
                progress = new Progress(true, progress.playlistId(), actualCount, false, false);
                proposals.saveProgress(owner, reference, progress);
            }

            stage = "INSERT_VIDEOS";
            while (progress.addedCount() < preview.videos().size()) {
                String videoId = preview.videos().get(progress.addedCount()).videoId();
                reservation.consume(WRITE_COST);
                progress = new Progress(true, progress.playlistId(), progress.addedCount(), true, false);
                proposals.saveProgress(owner, reference, progress);
                inserting = true;
                api.post("playlistItems", Map.of("part", "snippet", "fields", "id"), token,
                        Map.of("snippet", Map.of("playlistId", progress.playlistId(), "resourceId",
                                Map.of("kind", "youtube#video", "videoId", videoId))));
                inserting = false;
                progress = new Progress(true, progress.playlistId(), progress.addedCount() + 1, false, false);
                proposals.saveProgress(owner, reference, progress);
            }
            progress = new Progress(true, progress.playlistId(), progress.addedCount(), false, true);
            proposals.saveProgress(owner, reference, progress);
            return outcome(preview, progress, "COMPLETE", null, null);
        } catch (RecommendationException failure) {
            if ("CREATE_PLAYLIST".equals(stage) && progress.createAttempted() && !uncertain(failure.code())) {
                proposals.saveProgress(owner, reference, new Progress(false, null, 0, false, false));
            }
            if (inserting && !uncertain(failure.code())) {
                progress = new Progress(true, progress.playlistId(), progress.addedCount(), false, false);
                proposals.saveProgress(owner, reference, progress);
            }
            String status = progress.playlistId() == null ? "FAILED" : "PARTIAL";
            if ("CREATE_PLAYLIST".equals(stage) && uncertain(failure.code())) {
                status = "RECONCILIATION_REQUIRED";
            }
            return outcome(preview, progress, status, stage, failure.code().name(), failure.getMessage(),
                    inserting ? (uncertain(failure.code()) ? "UNVERIFIED" : "FAILED") : null);
        }
    }

    private List<String> validatedIds(List<String> candidateIds) {
        if (candidateIds == null || candidateIds.isEmpty()) {
            return List.of();
        }
        if (candidateIds.size() > limits.maxCandidates()
                || candidateIds.stream().anyMatch(id -> id == null || !id.matches("[A-Za-z0-9_-]{11}"))) {
            throw new IllegalArgumentException("Supply at most " + limits.maxCandidates() + " valid YouTube video IDs");
        }
        return candidateIds.stream().distinct().toList();
    }

    private String channelId(String token, DailyQuotaBudget.WorkflowReservation reservation) {
        reservation.consume(1);
        JsonNode items = api.get("channels", Map.of("part", "id", "mine", "true", "maxResults", "1",
                "fields", "items(id)"), token).path("items");
        if (items.isEmpty()) {
            throw new RecommendationException(Code.NO_YOUTUBE_CHANNEL);
        }
        return requiredId(items.path(0));
    }

    private String createPlaylist(Preview preview, Reference reference, String token,
                                  DailyQuotaBudget.WorkflowReservation reservation) {
        reservation.consume(WRITE_COST);
        return requiredId(api.post("playlists", Map.of("part", "snippet,status", "fields", "id"), token,
                Map.of("snippet", Map.of("title", preview.request().title(), "description", marker(reference)),
                        "status", Map.of("privacyStatus", "private"))));
    }

    private String findCreatedPlaylist(Reference reference, String token, DailyQuotaBudget.WorkflowReservation reservation) {
        var next = "";
        for (int page = 0; page < limits.maxPages(); page++) {
            reservation.consume(1);
            JsonNode response = api.get("playlists", Map.of("part", "snippet", "mine", "true",
                    "maxResults", "50", "fields", "nextPageToken,items(id,snippet/description)",
                    "pageToken", next), token);
            for (JsonNode item : response.path("items")) {
                if (marker(reference).equals(item.path("snippet").path("description").asString(""))) {
                    return requiredId(item);
                }
            }
            next = response.path("nextPageToken").asString("");
            if (next.isBlank()) break;
        }
        return null;
    }

    private int verifyPrefix(Preview preview, String playlistId, String token,
                             DailyQuotaBudget.WorkflowReservation reservation) {
        var positions = new TreeMap<Integer, String>();
        String next = "";
        for (int page = 0; page < limits.maxPages(); page++) {
            reservation.consume(1);
            JsonNode response = api.get("playlistItems", Map.of("part", "snippet", "playlistId", playlistId,
                    "maxResults", "50", "pageToken", next,
                    "fields", "nextPageToken,items(snippet(position,resourceId/videoId))"), token);
            for (JsonNode item : response.path("items")) {
                var snippet = item.path("snippet");
                int position = snippet.path("position").asInt(-1);
                var videoId = snippet.path("resourceId").path("videoId").asString("");
                if (position < 0 || positions.putIfAbsent(position, videoId) != null) return -1;
            }
            next = response.path("nextPageToken").asString("");
            if (next.isBlank()) break;
        }
        if (!next.isBlank() || positions.size() > preview.videos().size()) return -1;
        for (int i = 0; i < positions.size(); i++) {
            if (!preview.videos().get(i).videoId().equals(positions.get(i))) return -1;
        }
        return positions.size();
    }

    private static String marker(Reference reference) {
        return "Created by YouTube MCP. Proposal " + reference.proposalId();
    }

    private static String requiredId(JsonNode item) {
        String id = item.path("id").asString("");
        if (!id.matches("[A-Za-z0-9_-]{1,128}")) {
            throw new RecommendationException(Code.INVALID_RESPONSE);
        }
        return id;
    }

    private static boolean uncertain(Code code) {
        return code == Code.NETWORK_ERROR || code == Code.UPSTREAM_UNAVAILABLE || code == Code.INVALID_RESPONSE;
    }

    private static Outcome outcome(Preview preview, Progress progress, String status, String step, String message) {
        return outcome(preview, progress, status, step, null, message, null);
    }

    private static Outcome outcome(Preview preview, Progress progress, String status, String step, String code,
                                   String message, String currentVideoStatus) {
        var videos = new ArrayList<VideoOutcome>();
        for (int i = 0; i < preview.videos().size(); i++) {
            String result = i < progress.addedCount() ? "ADDED"
                    : i == progress.addedCount() && currentVideoStatus != null ? currentVideoStatus : "PENDING";
            videos.add(new VideoOutcome(preview.videos().get(i).videoId(), result));
        }
        String url = progress.playlistId() == null ? null : "https://www.youtube.com/playlist?list=" + progress.playlistId();
        return new Outcome(status, url, step, code, message, List.copyOf(videos));
    }

    public record Outcome(String status, String playlistUrl, String failedStep, String errorCode, String message,
                          List<VideoOutcome> videos) { }

    public record VideoOutcome(String videoId, String status) { }
}
