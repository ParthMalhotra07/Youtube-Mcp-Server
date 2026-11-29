---
title: Walkthrough of local similarity scoring from note to test
requirements: [FR-03, BR-05, SE-5]
type: project
author: PARTH-SUTARIA
date: 2026-11-28
---

# Walkthrough of local similarity scoring from note to test

Stage 4, Review. For the review I picked one requirement — FR-03, finding candidates and scoring them locally — and followed it through everything, the way I'd show it in the demo. Issue [#3](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/issues/3), [PR #7](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/pull/7).

**It starts in the notes.** [[projects/similar-video-discovery/stage-1-requirements]] is where I explain what FR-03 means and why "locally" matters. [[resources/youtube-search-list]] covers why there's no related-videos endpoint, and [[resources/tf-idf-and-cosine-similarity]] has the method and the hand-checked 0.366447. [[projects/similar-video-discovery/stage-2-design]] compares the scoring options and lands on the weights.

**Then the decision records.** [ADR 0005](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/blob/183310f/docs/adr/0005-similarity-method-and-weights.md) records the weighted average (text 0.60, category 0.15, channel 0.10, length 0.10, recency 0.05), the rule that unknown signals are left out (BR-05), and what I rejected. [ADR 0004](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/blob/183310f/docs/adr/0004-candidate-discovery-by-search.md) covers the single search.

**Then the code.** [`CandidateService.findCandidates`](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/blob/183310f/src/main/java/com/YoutubeMcp/YoutubeMcp/similarvideo/CandidateService.java) searches once and fetches one batch. [`SimilarityScorer.score`](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/blob/183310f/src/main/java/com/YoutubeMcp/YoutubeMcp/similarvideo/SimilarityScorer.java) fits TF-IDF over the source and the candidates, builds the signals for each one and combines only the ones it knows. The weights live in [`ScoringWeights`](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/blob/183310f/src/main/java/com/YoutubeMcp/YoutubeMcp/similarvideo/ScoringWeights.java) and are checked at startup.

**And finally the tests.** [`SimilarityScorerTest`](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/blob/183310f/src/test/java/com/YoutubeMcp/YoutubeMcp/similarvideo/SimilarityScorerTest.java) checks each signal, the full weighted sum, the rescaling when something's unknown, recency against a fixed clock, and a fixed "golden" ranking. [`SimilarVideoServiceIntegrationTest`](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/blob/183310f/src/test/java/com/YoutubeMcp/YoutubeMcp/similarvideo/SimilarVideoServiceIntegrationTest.java) runs the real service over the fake provider and checks the query, ranking and order. `CandidateServiceTest` covers batching, leaving out the source video, and the quota check.

The FR-03 row of the [traceability matrix](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/blob/183310f/docs/traceability/similar-video-discovery.md) ties the issue, PR and tests together (SE-5).

**What it showed me.** The chain is complete for FR-03. The weak spot is real-world evidence: the weights have only been checked on made-up examples, not against what people actually think is similar. Next: [[projects/similar-video-discovery/stage-4-review]].
