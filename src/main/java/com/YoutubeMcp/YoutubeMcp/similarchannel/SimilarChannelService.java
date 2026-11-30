package com.YoutubeMcp.YoutubeMcp.similarchannel;

import com.YoutubeMcp.YoutubeMcp.similarvideo.LogRedaction;
import com.YoutubeMcp.YoutubeMcp.similarvideo.QuotaBudgetExceededException;
import com.YoutubeMcp.YoutubeMcp.similarvideo.QuotaTracker;
import com.YoutubeMcp.YoutubeMcp.similarvideo.TextNormalizer;
import java.time.Duration;
import com.YoutubeMcp.YoutubeMcp.WorkflowLimits;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * Finds channels similar to a given seed channel (FR-2).
 *
 * <p>Workflow:
 * <ol>
 *   <li>Parse and validate the input (channel ID, @handle, /channel/ URL, or /@handle URL).
 *   <li>Reserve the workflow's estimated quota upfront before the first YouTube call (NFR-03, TQ-6).
 *   <li>Resolve the seed channel via {@code channels.list} ({@code id}, {@code forHandle}, or {@code forUsername}).
 *   <li>Discover candidates via {@code search.list} ({@code type=channel}) and batch-fetch metadata
 *       via {@code channels.list}.
 *   <li>Score locally, exclude the seed, deduplicate candidates, break ties deterministically, and return.
 * </ol>
 */
@Service
public class SimilarChannelService implements DisposableBean {

    private static final Logger log = LoggerFactory.getLogger(SimilarChannelService.class);

    static final String METHOD = "metadata-tfidf-channel-v1";
    static final String DISCLAIMER =
            "Metadata-based similarity, not YouTube's related channels. Similarity is computed by this server "
                    + "from public channel metadata (title, description, topic categories, country and language); "
                    + "YouTube has no related-channels endpoint.";
    static final Duration RESPONSE_TIME_LIMIT = Duration.ofSeconds(15);

    static final int MAX_RESULTS = 50;
    static final int DEFAULT_RESULTS = 10;
    private static final int MAX_QUERY_TERMS = 6;

    private final ChannelProvider provider;
    private final QuotaTracker quota;
    private final WorkflowLimits limits;
    private final Duration responseTimeLimit;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    public SimilarChannelService(ChannelProvider provider, QuotaTracker quota) {
        this(provider, quota, WorkflowLimits.DEFAULT);
    }

    @Autowired
    public SimilarChannelService(ChannelProvider provider, QuotaTracker quota, WorkflowLimits limits) {
        this.provider = provider;
        this.quota = quota;
        this.limits = limits;
        this.responseTimeLimit = RESPONSE_TIME_LIMIT;
    }

    /** Safe entry point: never throws. Returns Success or Failure. */
    public ChannelServiceResult<SimilarChannelResult> tryFindSimilar(String channelInput, Integer maxResults) {
        int limit = maxResults == null ? DEFAULT_RESULTS : maxResults;
        if (limit < 1 || limit > MAX_RESULTS) {
            return ChannelServiceResult.failure(ChannelErrorCode.INVALID_MAX_RESULTS);
        }

        Future<SimilarChannelResult> work;
        try {
            work = executor.submit(() -> findSimilar(channelInput, limit));
        } catch (RuntimeException e) {
            log.error("Failed to submit find_similar_channels: {}", LogRedaction.describe(e));
            return ChannelServiceResult.failure(ChannelErrorCode.INTERNAL_ERROR);
        }

        try {
            return ChannelServiceResult.success(work.get(responseTimeLimit.toMillis(), TimeUnit.MILLISECONDS));
        } catch (TimeoutException e) {
            work.cancel(true);
            return ChannelServiceResult.failure(ChannelErrorCode.RESPONSE_TIMEOUT);
        } catch (ExecutionException e) {
            return mapThrowable(e.getCause());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            work.cancel(true);
            return ChannelServiceResult.failure(ChannelErrorCode.INTERNAL_ERROR);
        } catch (RuntimeException e) {
            return mapThrowable(e);
        }
    }

    /** Direct entry point that throws typed channel/quota exceptions on failure. */
    public SimilarChannelResult findSimilar(String channelInput, int maxResults) {
        int limit = Math.max(1, Math.min(maxResults, MAX_RESULTS));
        var parsed = ChannelInputParser.parse(channelInput)
                .orElseThrow(() -> new ChannelInputException(ChannelErrorCode.EMPTY_INPUT));

        int singleAttemptCost = ChannelQuotaEstimator.estimateSimilarChannelRequest(limits.maxCandidates());
        try (var scope = quota.beginWorkflow(singleAttemptCost * (1 + RetryingChannelProvider.MAX_RETRIES))) {
            ChannelMetadata seed = switch (parsed) {
                case ChannelInputParser.ParsedInput.ById(String id) -> provider.getChannelById(id);
                case ChannelInputParser.ParsedInput.ByHandle(String handle) -> provider.getChannelByHandle(handle);
                case ChannelInputParser.ParsedInput.ByUsername(String username) -> provider.getChannelByUsername(username);
            };

            List<String> notices = new ArrayList<>();
            String query = buildQuery(seed);
            if (query.isBlank()) {
                notices.add("Insufficient channel metadata to search for similar channels.");
                return new SimilarChannelResult(
                        seed.id(), seed.title(), seed.url(),
                        List.of(), List.copyOf(notices), METHOD, DISCLAIMER,
                        SimilarChannelResult.UNTRUSTED_FIELDS, SimilarChannelResult.UNTRUSTED_CONTENT_NOTICE);
            }

            Set<String> seen = new LinkedHashSet<>(provider.searchChannelIds(query, limits.maxCandidates()));
            seen.remove(seed.id());
            List<String> uniqueIds = seen.stream().limit(limits.maxCandidates()).toList();

            if (uniqueIds.isEmpty()) {
                notices.add("No candidate channels were found for this channel.");
                return new SimilarChannelResult(
                        seed.id(), seed.title(), seed.url(),
                        List.of(), List.copyOf(notices), METHOD, DISCLAIMER,
                        SimilarChannelResult.UNTRUSTED_FIELDS, SimilarChannelResult.UNTRUSTED_CONTENT_NOTICE);
            }

            Map<String, ChannelMetadata> candidateMap = new LinkedHashMap<>();
            for (int from = 0; from < uniqueIds.size(); from += ChannelProvider.MAX_BATCH_SIZE) {
                int to = Math.min(from + ChannelProvider.MAX_BATCH_SIZE, uniqueIds.size());
                for (ChannelMetadata c : provider.getChannels(uniqueIds.subList(from, to))) {
                    if (c != null && c.id() != null && !c.id().equals(seed.id())) {
                        candidateMap.putIfAbsent(c.id(), c);
                    }
                }
            }

            int unavailable = uniqueIds.size() - candidateMap.size();
            if (unavailable > 0) {
                notices.add(unavailable + " candidate channel(s) were unavailable and skipped.");
            }

            List<ScoredChannel> scored = ChannelSimilarityScorer.score(seed, new ArrayList<>(candidateMap.values()));
            List<ScoredChannel> ranked = ChannelSimilarityScorer.rank(scored, limit);

            List<SimilarChannelResult.ChannelMatch> matches = new ArrayList<>(ranked.size());
            for (int i = 0; i < ranked.size(); i++) {
                ScoredChannel s = ranked.get(i);
                matches.add(new SimilarChannelResult.ChannelMatch(
                        i + 1,
                        s.channel().id(),
                        s.channel().title(),
                        s.channel().url(),
                        round(s.score()),
                        round(s.coverage())));
            }

            return new SimilarChannelResult(
                    seed.id(), seed.title(), seed.url(),
                    List.copyOf(matches), List.copyOf(notices), METHOD, DISCLAIMER,
                    SimilarChannelResult.UNTRUSTED_FIELDS, SimilarChannelResult.UNTRUSTED_CONTENT_NOTICE);
        }
    }

    static String buildQuery(ChannelMetadata seed) {
        Set<String> terms = new LinkedHashSet<>(TextNormalizer.tokenize(seed.title()));
        if (seed.topicCategories() != null) {
            for (String topic : seed.topicCategories()) {
                terms.addAll(TextNormalizer.tokenize(ChannelSimilarityScorer.topicLabel(topic)));
                if (terms.size() >= MAX_QUERY_TERMS) {
                    break;
                }
            }
        }
        if (terms.size() < 2) {
            terms.addAll(TextNormalizer.tokenize(seed.description()));
        }
        String query = terms.stream().limit(MAX_QUERY_TERMS).collect(Collectors.joining(" "));
        if (!query.isBlank()) {
            return query;
        }
        return seed.title() == null ? "" : seed.title().strip();
    }

    private static double round(double value) {
        return Math.round(value * 1000.0) / 1000.0;
    }

    private static ChannelServiceResult<SimilarChannelResult> mapThrowable(Throwable t) {
        Throwable current = t;
        for (int depth = 0; current != null && depth < 5; depth++) {
            switch (current) {
                case ChannelInputException e -> {
                    return ChannelServiceResult.failure(e.code());
                }
                case ChannelUnavailableException ignored -> {
                    return ChannelServiceResult.failure(ChannelErrorCode.CHANNEL_UNAVAILABLE);
                }
                case ChannelApiException e -> {
                    return ChannelServiceResult.failure(e.code());
                }
                case QuotaBudgetExceededException ignored -> {
                    return ChannelServiceResult.failure(ChannelErrorCode.QUOTA_BUDGET_EXCEEDED);
                }
                default -> current = current.getCause() == current ? null : current.getCause();
            }
        }
        log.error("Unexpected failure in find_similar_channels: {}", LogRedaction.describe(t));
        return ChannelServiceResult.failure(ChannelErrorCode.INTERNAL_ERROR);
    }

    @Override
    public void destroy() {
        executor.shutdownNow();
    }
}
