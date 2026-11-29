---
title: Design of similar video discovery
requirements: [FR-01, FR-02, FR-03, FR-04, FR-05, BR-04, BR-05]
type: project
author: PARTH-SUTARIA
date: 2026-11-26
---

# Design of similar video discovery

Stage 2, Design — part of [[projects/similar-video-discovery/feature-overview]]. After [[projects/similar-video-discovery/stage-1-review]]. [PR #7](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/pull/7).

The goal here was to find and score candidates within the quota, in a way I could explain to a user and test without ever calling YouTube.

## Finding candidates

I had three ideas. One text search followed by one batch lookup costs about 102 units and is simple, but it's only as good as the source video's title and tags. Searching by channel or category is cheap but hopelessly broad. Running several searches and merging them would find more, but at 100 units a search it's out of reach.

I went with the single search (FR-03). The query is the top 8 TF-IDF terms of the title and tags — a title word counts 3, a tag word 2 — and I leave the description out because it mostly adds noise. Then one batch fetch of up to 50 videos. This is written up in [ADR 0004](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/blob/183310f/docs/adr/0004-candidate-discovery-by-search.md); the background is in [[resources/youtube-search-list]].

## Scoring

Text similarity alone was the simplest option but ignores obvious clues like "same channel". Embeddings or learned weights might score better, but they need a model or labelled data I don't have. So: a weighted average of metadata signals, each between 0 and 1.

The final weights are text (TF-IDF cosine) 0.60, same category 0.15, same channel 0.10, similar length 0.10 and recency 0.05, where recency halves for every year of age and is measured against a clock I can fix in tests. Tag overlap is still computed but weighted 0, because tags already count inside the text score. If a signal can't be known — no tags, no category, no length, no date — it's left out and the others are scaled up, and each result reports how much of the weight was actually known (`coverage`). That's BR-05. Ties go to the newer video, then the video ID, so the same input always gives the same order.

I should be honest that my first weights were different: 0.55 text, 0.20 tags, 0.10, 0.10, 0.05 and no recency. I changed them to match the spec once I compared against it. See [ADR 0005](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/blob/183310f/docs/adr/0005-similarity-method-and-weights.md) and [[resources/tf-idf-and-cosine-similarity]].

## How the pieces fit together

I split the work so each part could be understood and tested on its own:

- `VideoIdParser` turns a link or ID into a checked ID. Pure logic, lots of nasty inputs, no network (FR-01).
- `YouTubeProvider` with `YouTubeApiProvider` behind it is the only thing that talks to YouTube, so everything else can use a fake (FR-02, NFR-Q03; [ADR 0003](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/blob/183310f/docs/adr/0003-youtube-provider-interface.md)).
- `MetadataSanitizer` cleans the uploader text once, as it arrives ([[resources/untrusted-video-metadata]]).
- `CandidateQueryBuilder` and `CandidateService` build the query, search and fetch the batch (FR-03).
- `TextNormalizer`, `DocumentTerms`, `TfIdfVectorizer` and `CosineSimilarity` turn text into a number, one checkable step at a time.
- `SimilarityScorer` works out the signals and score; `Ranker` handles order, the minimum score and the limit (FR-03, FR-04).
- `SimilarVideoService` ties it all together, enforces the 15-second limit and never throws.
- `SimilarVideosTool` is deliberately thin: it just turns the result into MCP JSON (FR-04, FR-05).

Around the API client sit a cache, a retry layer and the quota tracker, in that order — see [[resources/caching-and-retry-for-youtube-calls]] and [ADR 0006](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/blob/183310f/docs/adr/0006-caching-and-retry.md).

## Checking quota before any call

`QuotaEstimator` works out what the whole request will cost up front: 1 + 100 + 1 = 102 units for up to 50 candidates. `SimilarVideoService` then asks `QuotaTracker.ensureAvailable(102)` before the first YouTube call. If today's budget can't cover it, the user gets `QUOTA_BUDGET_EXCEEDED` and YouTube is never contacted (NFR-P04). After that, `QuotaTrackingProvider` charges each real call — retries included — just before sending it. The budget is 10,000 by default (`youtube.quota.daily-budget`) and resets at midnight Pacific.

## What comes back

Only a fixed set of fields leaves the server: `status`, `source`, `items` (rank, ID, title, channel, URL, length, score, coverage), `method`, `disclaimer`, `untrustedFields`, `untrustedContentNotice` and `notices`. A failure looks like `{"status": "failure", "error": {code, message}}` with `isError: true`. More on that in [[resources/similar-video-output-for-playlists]].

Next: [[projects/similar-video-discovery/stage-2-review]].
