# SimilarityScorer

Source: [`SimilarityScorer.java`](../../../src/main/java/com/YoutubeMcp/YoutubeMcp/similarvideo/SimilarityScorer.java)  
Kind: class  
Requirements: BR-05

## What it does

Scores how similar each candidate is to the source video, from metadata only (the YouTube API offers no related-videos endpoint). The score is a weighted average of six signals: TF-IDF cosine of the text, tag overlap, same category, same channel, closeness in length and how recently the candidate was published. Recency is measured against an injectable `Clock`, so tests are repeatable.

**Unknown is not a match or a mismatch (BR-05).** A signal that cannot be computed because a video lacks the data (no tags, no category, unknown length, unknown publish date) is left out, and the remaining weights are renormalised so they still add up to 1. The text signal is always known.

Inputs are bounded so one request cannot make scoring expensive: at most `MAX_SCORED_CANDIDATES` candidates are scored (the rest are ignored) and at most `MAX_TAGS_PER_VIDEO` tags per video are compared. Text length is already bounded by `TextNormalizer` and `MetadataSanitizer`.

## Members

- `static final Duration RECENCY_HALF_LIFE`: Age at which the recency signal has dropped to one half.
- `public List<ScoredVideo> score(VideoMetadata source, List<VideoMetadata> allCandidates)`: Scores every candidate.
- `private ScoredVideo combine(VideoMetadata candidate, SimilaritySignals s)`: Weighted average over the known signals only.
- `private static Set<String> normalizedTags(VideoMetadata video)`: Tags compared whole, ignoring case and surrounding spaces.
- `static double jaccard(Set<String> a, Set<String> b)`: Shared tags divided by all distinct tags of both videos; 0 when there are no tags at all.
- `private static Double same(String a, String b)`: 1 if equal, 0 if different, null (unknown) if either side is missing or blank.
- `static Double durationCloseness(Duration a, Duration b)`: Shorter length divided by longer length: 1 for equal lengths, near 0 for very different ones.
- `static Double recency(Instant publishedAt, Instant now)`: 1 for a video published now (or, through clock skew, in the future), halving every `RECENCY_HALF_LIFE`.

## Implementation notes

- `combine` keeps two running totals in a small array: the weighted sum of the known signals and the total weight of those signals. The score is the first divided by the second, and the second is the reported coverage.
- Recency is `0.5 ^ (age in days / 365)` against the injected clock, so a video published a year ago scores 0.5 and one published two years ago 0.25. A publish date in the future (clock skew) counts as now.
