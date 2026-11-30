package com.YoutubeMcp.YoutubeMcp.similarvideo;

import com.YoutubeMcp.YoutubeMcp.WorkflowLimits;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * Finds candidate videos that might be similar to a source video: search for ids, then fetch
 * their metadata in batches. The source video and duplicates are removed. The quota the work
 * needs is checked before any call is made, and the number of candidates is capped.
 */
@Service
public class CandidateService {

    /** Upper limit on candidates per request: one search page, which keeps cost and scoring time bounded. */
    public static final int MAX_CANDIDATES = 50;

    private final YouTubeProvider provider;
    private final QuotaTracker quota;
    private final WorkflowLimits limits;

    public CandidateService(YouTubeProvider provider, QuotaTracker quota) {
        this(provider, quota, WorkflowLimits.DEFAULT);
    }

    @Autowired
    public CandidateService(YouTubeProvider provider, QuotaTracker quota, WorkflowLimits limits) {
        this.provider = provider;
        this.quota = quota;
        this.limits = limits;
    }

    int candidateLimit() {
        return limits.maxCandidates();
    }

    /**
     * @param maxCandidates wanted number of candidates; values outside 1 to {@value #MAX_CANDIDATES} are clamped
     * @throws QuotaBudgetExceededException before any API call, if the budget cannot cover the work
     */
    public CandidateResult findCandidates(VideoMetadata source, int maxCandidates) {
        int limit = Math.max(1, Math.min(maxCandidates, candidateLimit()));
        quota.ensureAvailable(QuotaEstimator.estimateCandidateDiscovery(limit));

        Set<String> ids = new LinkedHashSet<>(provider.searchVideoIds(CandidateQueryBuilder.build(source), limit));
        ids.remove(source.id());
        if (ids.isEmpty()) {
            return new CandidateResult(List.of(), 0, List.of("No candidate videos were found for this video."));
        }

        Map<String, VideoMetadata> candidates = new LinkedHashMap<>();
        List<String> idList = ids.stream().limit(limit).toList();
        for (int from = 0; from < idList.size(); from += YouTubeProvider.MAX_BATCH_SIZE) {
            int to = Math.min(from + YouTubeProvider.MAX_BATCH_SIZE, idList.size());
            for (VideoMetadata video : provider.getVideos(idList.subList(from, to))) {
                if (!video.id().equals(source.id())) {
                    candidates.putIfAbsent(video.id(), video);
                }
            }
        }

        int unavailable = idList.size() - candidates.size();
        List<String> notices = unavailable > 0
                ? List.of(unavailable + " candidate video(s) were unavailable and skipped.")
                : List.of();
        return new CandidateResult(List.copyOf(candidates.values()), unavailable, notices);
    }
}
