package com.YoutubeMcp.YoutubeMcp.similarvideo;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * Finds videos similar to a given one (FR-01 to FR-05): parse the URL or ID, check the quota for
 * the whole request, fetch the source video, find candidates, score them, rank them, and build the
 * result. Each step is done by the class that owns it; this class only connects them.
 *
 * <p>{@link #tryFindSimilar} is the safe entry point: it validates the input, limits the response
 * time (NFR-P02) and turns every failure into a {@link ServiceResult.Failure} with an error code and
 * a readable message, so nothing is thrown to the caller.
 */
@Service
public class SimilarVideoService implements DisposableBean {

    private static final Logger log = LoggerFactory.getLogger(SimilarVideoService.class);

    static final String METHOD = "metadata-tfidf-weighted-v1";
    /** BR-04: say plainly what the results are and are not. */
    static final String DISCLAIMER = "Metadata-based similarity, not YouTube's related videos. Similarity is "
            + "computed by this server from public video metadata (title, tags, description, category, channel "
            + "and length); YouTube's own related or recommended videos are not available through its API.";
    /** Shown instead of a length when YouTube did not report one; never shown as 0 (NFR-Q06). */
    static final String DURATION_UNAVAILABLE = "unavailable";
    /** NFR-P02: a request must answer within 15 seconds. */
    static final Duration RESPONSE_TIME_LIMIT = Duration.ofSeconds(15);

    private final YouTubeProvider provider;
    private final CandidateService candidateService;
    private final SimilarityScorer scorer;
    private final QuotaTracker quota;
    private final SimilarityProperties properties;
    private final Duration responseTimeLimit;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    @Autowired
    public SimilarVideoService(YouTubeProvider provider, CandidateService candidateService, SimilarityScorer scorer,
            QuotaTracker quota, SimilarityProperties properties) {
        this(provider, candidateService, scorer, quota, properties, RESPONSE_TIME_LIMIT);
    }

    SimilarVideoService(YouTubeProvider provider, CandidateService candidateService, SimilarityScorer scorer,
            QuotaTracker quota, SimilarityProperties properties, Duration responseTimeLimit) {
        this.provider = provider;
        this.candidateService = candidateService;
        this.scorer = scorer;
        this.quota = quota;
        this.properties = properties;
        this.responseTimeLimit = responseTimeLimit;
    }

    /**
     * Safe entry point for the tool: never throws.
     *
     * @param maxResults 1 to 50, or null for the default (10); anything else is rejected, not clamped,
     *                   so the user knows the request was not followed
     */
    public ServiceResult<SimilarVideoResult> tryFindSimilar(String videoUrlOrId, Integer maxResults) {
        int limit = maxResults == null ? Ranker.DEFAULT_RESULTS : maxResults;
        if (limit < 1 || limit > Ranker.MAX_RESULTS) {
            return ServiceResult.failure(ErrorCode.INVALID_MAX_RESULTS);
        }

        Future<SimilarVideoResult> work;
        try {
            work = executor.submit(() -> findSimilar(videoUrlOrId, limit));
        } catch (RuntimeException e) {
            log.error("Could not start a similar-videos request: {}", LogRedaction.describe(e));
            return ServiceResult.failure(ErrorCode.INTERNAL_ERROR);
        }
        try {
            return ServiceResult.success(work.get(responseTimeLimit.toMillis(), TimeUnit.MILLISECONDS));
        } catch (TimeoutException e) {
            work.cancel(true);
            log.warn("Similar-videos request exceeded {} and was cancelled", responseTimeLimit);
            return ServiceResult.failure(ErrorCode.RESPONSE_TIMEOUT);
        } catch (ExecutionException e) {
            return fromFailure(e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            work.cancel(true);
            return ServiceResult.failure(ErrorCode.INTERNAL_ERROR);
        }
    }

    /**
     * Maps a failure to its error code. Known failures carry their own, even when a library wrapped
     * them in another exception; anything else is logged (redacted) and hidden behind INTERNAL_ERROR.
     */
    private static ServiceResult<SimilarVideoResult> fromFailure(Throwable failure) {
        return switch (knownCause(failure)) {
            case InvalidVideoIdException e -> ServiceResult.failure(e.errorCode());
            case YouTubeApiException e -> {
                log.info("Similar-videos request failed: {}", e.errorCode());
                yield ServiceResult.failure(e.errorCode());
            }
            case null, default -> {
                log.error("Unexpected failure in a similar-videos request: {}", LogRedaction.describe(failure));
                yield ServiceResult.failure(ErrorCode.INTERNAL_ERROR);
            }
        };
    }

    /** The first known failure in the cause chain (up to five levels), or the failure itself. */
    private static Throwable knownCause(Throwable failure) {
        Throwable current = failure;
        for (int depth = 0; current != null && depth < 5; depth++) {
            if (current instanceof InvalidVideoIdException || current instanceof YouTubeApiException) {
                return current;
            }
            current = current.getCause() == current ? null : current.getCause();
        }
        return failure;
    }

    /**
     * The request itself. Throws {@link InvalidVideoIdException} or {@link YouTubeApiException} on
     * failure; use {@link #tryFindSimilar} unless you want the exceptions.
     */
    public SimilarVideoResult findSimilar(String videoUrlOrId, int maxResults) {
        String videoId = VideoIdParser.extract(videoUrlOrId);

        // Reserve the workflow upper bound upfront before any API call (NFR-03, TQ-6);
        // provider calls draw from this hold without double-counting, and cache hits release unused hold.
        int candidateLimit = candidateService.candidateLimit();
        int singleAttemptCost = QuotaEstimator.estimateSimilarVideoRequest(candidateLimit);
        try (var scope = quota.beginWorkflow(singleAttemptCost * (1 + RetryingYouTubeProvider.MAX_RETRIES))) {
            VideoMetadata source = provider.getVideo(videoId);
            CandidateResult candidates = candidateService.findCandidates(source, candidateLimit);
            List<ScoredVideo> ranked = Ranker.rank(scorer.score(source, candidates.candidates()), maxResults,
                    properties.minimumScore());

            List<SimilarVideoResult.SimilarVideo> items = new ArrayList<>();
            for (int i = 0; i < ranked.size(); i++) {
                items.add(toItem(i + 1, ranked.get(i)));
            }
            return new SimilarVideoResult(SimilarVideoResult.STATUS_SUCCESS, toSource(source), items, METHOD, DISCLAIMER,
                    SimilarVideoResult.UNTRUSTED_FIELDS, SimilarVideoResult.UNTRUSTED_CONTENT_NOTICE, candidates.notices());
        }
    }

    private static SimilarVideoResult.SourceVideo toSource(VideoMetadata video) {
        return new SimilarVideoResult.SourceVideo(video.id(), video.title(), video.channelTitle(), watchUrl(video.id()));
    }

    private static SimilarVideoResult.SimilarVideo toItem(int rank, ScoredVideo scored) {
        VideoMetadata video = scored.video();
        boolean knownLength = video.duration() != null && !video.duration().isNegative() && !video.duration().isZero();
        return new SimilarVideoResult.SimilarVideo(
                rank,
                video.id(),
                video.title(),
                video.channelTitle(),
                watchUrl(video.id()),
                knownLength ? video.duration().toString() : null,
                knownLength ? DurationFormat.clock(video.duration()) : DURATION_UNAVAILABLE,
                round(scored.score()),
                round(scored.coverage()));
    }

    static String watchUrl(String videoId) {
        return "https://www.youtube.com/watch?v=" + videoId;
    }

    private static double round(double value) {
        return Math.round(value * 1000.0) / 1000.0;
    }

    @Override
    public void destroy() {
        executor.shutdownNow();
    }
}
