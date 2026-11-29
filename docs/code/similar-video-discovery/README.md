# Similar video discovery: code guide

One page per class in `src/main/java/com/YoutubeMcp/YoutubeMcp/similarvideo`. The code keeps its Javadoc but has no inline comments; explanations of individual lines live in the "Implementation notes" section of each page. See also the feature guide [similar-video-discovery.md](../../similar-video-discovery.md).

| Class | Purpose |
|---|---|
| [ApiKeyCredentials](ApiKeyCredentials.md) | API-key authentication. |
| [CacheProperties](CacheProperties.md) | How long YouTube answers are kept (`youtube.cache.*`). |
| [CachingYouTubeProvider](CachingYouTubeProvider.md) | Keeps recent YouTube answers in memory so repeated requests cost no quota and no time (NFR-P03). |
| [CandidateQueryBuilder](CandidateQueryBuilder.md) | Builds the search text used to find candidate videos. |
| [CandidateResult](CandidateResult.md) | Candidates found for a source video, plus what was left out and why, so an empty or reduced result is explained rather than silent. |
| [CandidateService](CandidateService.md) | Finds candidate videos that might be similar to a source video: search for ids, then fetch their metadata in batches. |
| [CosineSimilarity](CosineSimilarity.md) | Cosine similarity between two sparse vectors: 1 means the same direction (same words in the same proportions), 0 means no word in common. |
| [CredentialsInterceptor](CredentialsInterceptor.md) | Adds the credentials to every outgoing YouTube request. |
| [DocumentTerms](DocumentTerms.md) | Counts the words of a video's metadata, giving more weight to the fields that describe the video best: a title word counts 3, a tag word 2 and a description word 1. |
| [DurationFormat](DurationFormat.md) | Formats a video length for people: `mm:ss` under an hour, `h:mm:ss` from an hour up. |
| [DurationParser](DurationParser.md) | Parses the ISO-8601 durations returned by the YouTube API, e.g. `PT1H2M3S`. |
| [ErrorCode](ErrorCode.md) | Machine-readable error codes for similar-video discovery (SRS 3.1). |
| [InvalidVideoIdException](InvalidVideoIdException.md) | Thrown when a video URL or ID fails validation. |
| [LogRedaction](LogRedaction.md) | Removes secrets from text before it is logged (NFR-SEC02). |
| [MetadataSanitizer](MetadataSanitizer.md) | Cleans everything that comes from the YouTube API before the rest of the feature sees it (NFR-SEC05). |
| [QuotaBudgetExceededException](QuotaBudgetExceededException.md) | Thrown before any API call when a request would use more quota than the local daily budget has left (NFR-P04). |
| [QuotaEstimator](QuotaEstimator.md) | Estimates the quota a request will use, before any call is made (NFR-P03, NFR-P04). |
| [QuotaProperties](QuotaProperties.md) | Local daily quota budget, default 10,000 units (the standard YouTube Data API allowance). |
| [QuotaTracker](QuotaTracker.md) | Local daily quota budget. |
| [QuotaTrackingProvider](QuotaTrackingProvider.md) | Charges the quota budget before every API call and rejects the call if the budget cannot cover it. |
| [Ranker](Ranker.md) | Orders scored candidates from most to least similar and keeps the top ones. |
| [RetryingYouTubeProvider](RetryingYouTubeProvider.md) | Tries a call again when YouTube says it is briefly overloaded (rate limited, 429) or failing (5xx): at most `MAX_RETRIES` more times, waiting longer each time with random jitter so many clients do not retry in step. |
| [ScoredVideo](ScoredVideo.md) | A candidate video with its overall similarity to the source and the signals behind it. |
| [ScoringWeights](ScoringWeights.md) | How much each similarity signal counts in the final score. |
| [ServiceResult](ServiceResult.md) | The outcome of a request: either a value or a failure with an `ErrorCode` and a message a person can read (SRS 3.1). |
| [SimilarVideoConfiguration](SimilarVideoConfiguration.md) | Spring wiring for similar-video discovery: binds the `youtube.*` settings and builds the scorer, the credentials, the quota tracker and the layered YouTube provider. |
| [SimilarVideoResult](SimilarVideoResult.md) | What the similar-videos tool returns: the source video, the ranked similar videos, and how they were found. |
| [SimilarVideoService](SimilarVideoService.md) | Finds videos similar to a given one (FR-01 to FR-05): parse the URL or ID, check the quota for the whole request, fetch the source video, find candidates, score them, rank them, and build the result. |
| [SimilarVideosTool](SimilarVideosTool.md) | MCP entry point for feature 4.1 (FR-01 to FR-05). |
| [SimilarityProperties](SimilarityProperties.md) | Similarity settings from configuration (`youtube.similarity.*`). |
| [SimilarityScorer](SimilarityScorer.md) | Scores how similar each candidate is to the source video, from metadata only (the YouTube API offers no related-videos endpoint). |
| [SimilaritySignals](SimilaritySignals.md) | The individual similarity signals between a source video and one candidate, each between 0 and 1, kept next to the final score so a result can be explained. |
| [TextNormalizer](TextNormalizer.md) | Turns free text (titles, tags, descriptions) into comparable word tokens: Unicode-normalised, lower case, without links or punctuation, and without common English filler words. |
| [TfIdfVectorizer](TfIdfVectorizer.md) | TF-IDF weighting, fitted on the source video plus its candidates. |
| [VideoIdParser](VideoIdParser.md) | Extracts and validates the 11-character YouTube video ID from a URL or a bare ID (FR-01). |
| [VideoMetadata](VideoMetadata.md) | Public metadata of one video, as needed for similarity scoring. |
| [VideoUnavailableException](VideoUnavailableException.md) | The video is private, deleted or otherwise unavailable. |
| [YouTubeApiException](YouTubeApiException.md) | A failure talking to the YouTube Data API. |
| [YouTubeApiProvider](YouTubeApiProvider.md) | `YouTubeProvider` backed by the YouTube Data API (`videos.list` and `search.list`). |
| [YouTubeCredentials](YouTubeCredentials.md) | How requests to the YouTube Data API are authenticated. |
| [YouTubeProperties](YouTubeProperties.md) | YouTube Data API settings for similar-video discovery. |
| [YouTubeProvider](YouTubeProvider.md) | Boundary between similar-video discovery and the YouTube Data API (NFR-Q03), so the rest of the feature can be tested with a fake provider and no network. |
