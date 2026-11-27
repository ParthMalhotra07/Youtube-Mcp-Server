package com.YoutubeMcp.YoutubeMcp.similarvideo;

import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * Finds videos similar to a given one (FR-01 to FR-04): parse the URL or ID, check the quota for
 * the whole request, fetch the source video, find candidates, score them, rank them, and build the
 * result. Each step is done by the class that owns it; this class only connects them.
 */
@Service
public class SimilarVideoService {

    static final String METHOD = "metadata-tfidf-weighted-v1";
    /** BR-04: say plainly what the results are and are not. */
    static final String DISCLAIMER = "Metadata-based similarity, not YouTube's related videos. Similarity is "
            + "computed by this server from public video metadata (title, tags, description, category, channel "
            + "and length); YouTube's own related or recommended videos are not available through its API.";

    private final YouTubeProvider provider;
    private final CandidateService candidateService;
    private final SimilarityScorer scorer;
    private final QuotaTracker quota;
    private final SimilarityProperties properties;

    public SimilarVideoService(YouTubeProvider provider, CandidateService candidateService, SimilarityScorer scorer,
            QuotaTracker quota, SimilarityProperties properties) {
        this.provider = provider;
        this.candidateService = candidateService;
        this.scorer = scorer;
        this.quota = quota;
        this.properties = properties;
    }

    public SimilarVideoResult findSimilar(String videoUrlOrId, int maxResults) {
        String videoId = VideoIdParser.extract(videoUrlOrId);

        // The whole request (source, search, one batch) must fit the budget before any call is made.
        quota.ensureAvailable(QuotaEstimator.estimateSimilarVideoRequest(CandidateService.MAX_CANDIDATES));

        VideoMetadata source = provider.getVideo(videoId);
        CandidateResult candidates = candidateService.findCandidates(source, CandidateService.MAX_CANDIDATES);
        List<ScoredVideo> ranked = Ranker.rank(scorer.score(source, candidates.candidates()), maxResults,
                properties.minimumScore());

        List<SimilarVideoResult.SimilarVideo> items = new ArrayList<>();
        for (int i = 0; i < ranked.size(); i++) {
            items.add(toItem(i + 1, ranked.get(i)));
        }
        return new SimilarVideoResult(toSource(source), items, METHOD, DISCLAIMER,
                SimilarVideoResult.UNTRUSTED_FIELDS, SimilarVideoResult.UNTRUSTED_CONTENT_NOTICE, candidates.notices());
    }

    private static SimilarVideoResult.SourceVideo toSource(VideoMetadata video) {
        return new SimilarVideoResult.SourceVideo(video.id(), video.title(), video.channelTitle(), watchUrl(video.id()));
    }

    private static SimilarVideoResult.SimilarVideo toItem(int rank, ScoredVideo scored) {
        VideoMetadata video = scored.video();
        return new SimilarVideoResult.SimilarVideo(
                rank,
                video.id(),
                video.title(),
                video.channelTitle(),
                watchUrl(video.id()),
                video.duration().toString(),
                DurationFormat.clock(video.duration()),
                round(scored.score()),
                round(scored.coverage()));
    }

    static String watchUrl(String videoId) {
        return "https://www.youtube.com/watch?v=" + videoId;
    }

    private static double round(double value) {
        return Math.round(value * 1000.0) / 1000.0;
    }
}
