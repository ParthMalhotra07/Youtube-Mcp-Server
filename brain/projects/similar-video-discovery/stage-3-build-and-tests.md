---
title: Building and testing similar video discovery
requirements: [FR-01, FR-02, FR-03, FR-04, FR-05, BR-05, TQ-8]
type: project
author: PARTH-SUTARIA
date: 2026-11-28
---

# Building and testing similar video discovery

Stage 3, Testing and CI — part of [[projects/similar-video-discovery/feature-overview]]. After [[projects/similar-video-discovery/stage-2-review]]. [PR #7](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/pull/7).

I built this in small steps, each one reviewed and committed separately, and tried to prove every requirement with a test that would actually fail if the behaviour broke — without the live API or a real key.

## What I built, roughly in order

1. **Checking the link or ID** (FR-01). `VideoIdParser.extract` parses with `java.net.URI`, checks the host against an allowlist, allows only http/https, caps the length at 2,048 and insists on `[A-Za-z0-9_-]{11}`. `DurationParser.parse` returns an empty `Optional` for a bad length instead of 0. `ErrorCode` and `InvalidVideoIdException` never echo what the user typed.
2. **The key.** `YouTubeProperties` reads `YOUTUBE_API_KEY` and hides it in `toString`. Only `.env.example` is committed.
3. **The source video** (FR-02). `YouTubeProvider` and `YouTubeApiProvider.getVideo` over `RestClient`, with the key in the `x-goog-api-key` header and every HTTP failure mapped to an `ErrorCode` (FR-05).
4. **Candidates and quota** (FR-03). `searchVideoIds`, `getVideos` in batches of 50, `CandidateQueryBuilder`, `CandidateService`, plus `YouTubeCredentials` and `CredentialsInterceptor`. Then `QuotaEstimator`, `QuotaTracker` and `QuotaTrackingProvider` for the budget.
5. **Text handling.** `TextNormalizer.tokenize`, `DocumentTerms.weightedTerms`, `TfIdfVectorizer.fit`/`vectorize` and `CosineSimilarity.between`, with `MetadataSanitizer.sanitize` cleaning everything at the door.
6. **Scoring.** `SimilarityScorer.score` builds `SimilaritySignals` for each candidate; `ScoringWeights` and `SimilarityProperties` refuse bad weights at startup; `Ranker.rank` orders, filters and limits.
7. **Service and tool** (FR-04, FR-05). `SimilarVideoService.tryFindSimilar` checks `maxResults`, applies the 15-second limit and returns a `ServiceResult` instead of throwing. `SimilarVideosTool.findSimilarVideos` is the read-only `@McpTool`.
8. **Hardening.** `CachingYouTubeProvider`, `RetryingYouTubeProvider` and `LogRedaction`.
9. **Closing the spec gaps** on 29 November: the `status` field, recency and the spec weights, the TF-IDF search query (`DocumentTerms.titleAndTagTerms`), and a page per class under `docs/code/` instead of inline comments.

## Tests, and why each kind

- **Unit tests** for the logic with lots of edge cases — `VideoIdParserTest` alone has 44 cases — and hand-computed numbers like 0.366447 in `TfIdfVectorizerTest` and `CosineSimilarityTest`. `SimilarityScorerTest`, `RankerTest` and `CandidateQueryBuilderTest` cover scoring and the query.
- **Provider tests** (`YouTubeApiProviderTest`, `YouTubeApiProviderSearchTest`) run against a mock HTTP server, so I can check every field and every kind of HTTP failure (FR-02, FR-05).
- **Integration tests.** `SimilarVideoServiceIntegrationTest` runs the real service over `FakeYouTubeProvider`; `SimilarVideoTestStack` wires the whole real stack over fixtures. Both go from a video ID all the way to JSON with no network.
- **End to end.** `SimilarVideosMcpSmokeTest` and `AllFeaturesSystemTest` start the app and call the tool over MCP, checking its schema and read-only hints (FR-04).
- **Negative tests.** `ErrorCodeMatrixTest` produces every one of the 21 error codes; others cover timeouts, dropped connections, 429s, outages and broken JSON (FR-05, NFR-Q02).
- **Quota tests.** An over-budget request makes zero calls; each retry is charged; a cache hit is free; 400 parallel charges never overshoot the budget (NFR-P03, NFR-P04).
- **Security tests.** Prompt-injection text in every metadata field; the key appearing only in the header for nine different kinds of answer; log redaction; a check that fixtures contain no real data (NFR-SEC01, NFR-SEC02, NFR-SEC05, NFR-SEC06).
- **Performance.** `ScoringPerformanceTest` scores 100 large candidates in about 0.07 s, well under the 2-second limit (NFR-P01).

After each round of tests I deliberately broke the code — took out the quota check, the source filter, the strict encoding — to make sure the tests actually failed, then put it back.

**Fixtures.** There are fifteen hand-written JSON files in `src/test/resources/fixtures/`, shaped like the documented responses, with made-up IDs, titles like "Sample Cooking Video" and channel IDs like `UCsyntheticchannel0001`. A test checks them for anything that looks real, key-shaped strings are built at runtime, and CI scans all of history with Gitleaks. The tests only ever need the dummy key `test` (NFR-SEC06).

**Where it stands.** 712 tests pass, 9 skipped on purpose. CI on PR #7 runs the build, tests, Checkstyle, the secret scan and the validators — see [[resources/similar-video-local-verification]].

## Things that went wrong along the way

- **"unexpected EOF" when writing files from the shell.** I assumed it was quoting and tried escaping things. It turned out to be an apostrophe inside a here-document; I switched to writing files directly.
- **A scheduled commit that never happened.** I thought the job had crashed. Actually a long `sleep` had frozen while my laptop was asleep. I replaced it with a loop that keeps checking the clock, and added push retries.
- **`part` was being sent as `snippet%2CcontentDetails`.** I suspected Spring. It was me — I'd strictly encoded every parameter. Now only `q` and `id`, the ones carrying outside text, get that treatment.
- **A test kept throwing an old exception.** I went looking for a bug in the service, but the problem was re-stubbing a mock with `when(...)`, which calls the old stub. `doThrow`/`doReturn` fixed it. I made the same mistake twice.
- **A "break the code" run where nothing failed.** I thought my tests were weak. In fact my broken version didn't even compile, so nothing ran at all. Now I read the build summary first.
- **The smoke test wouldn't compile** because MCP SDK 2.0 returns the input schema as a `Map`.
- **CI's secret scan failed after I rewrote history.** It looked like a new leak, but `.gitleaksignore` lists commits by hash. I now keep both old and new hashes, because a teammate's branch still contains the old commit.

The real bugs are in [[projects/similar-video-discovery/stage-3-defect-log]]. Next: [[projects/similar-video-discovery/stage-3-review]].
