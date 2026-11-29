---
title: Similar video discovery
requirements: [FR-01, FR-02, FR-03, FR-04, FR-05, BR-04, BR-05]
type: project
author: PARTH-SUTARIA
date: 2026-11-21
---

# Similar video discovery

Owner: Parth Sutaria (`PARTH-SUTARIA`). This is my feature, SRS §4.1: you give it one YouTube video and it gives back a ranked list of similar videos, worked out from public metadata on our own server. Everything is on [PR #7](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/pull/7).

| Requirement | Issue | Research | Code and tests |
| --- | --- | --- | --- |
| FR-01 | [#1](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/issues/1) | [[resources/youtube-api-error-reasons]] | [`VideoIdParser`](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/blob/183310f/src/main/java/com/YoutubeMcp/YoutubeMcp/similarvideo/VideoIdParser.java), `VideoIdParserTest` |
| FR-02 | [#2](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/issues/2) | [[resources/youtube-videos-list]], [[resources/youtube-api-key-handling]], [[resources/untrusted-video-metadata]] | [`YouTubeApiProvider`](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/blob/183310f/src/main/java/com/YoutubeMcp/YoutubeMcp/similarvideo/YouTubeApiProvider.java), `MetadataSanitizer`, `YouTubeApiProviderTest` |
| FR-03 | [#3](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/issues/3) | [[resources/youtube-search-list]], [[resources/youtube-quota-costs]], [[resources/tf-idf-and-cosine-similarity]] | `CandidateService`, `SimilarityScorer`, `SimilarityScorerTest`, `SimilarVideoServiceIntegrationTest` |
| FR-04 | [#4](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/issues/4) | [[resources/mcp-tools-in-spring-boot]], [[resources/similar-video-output-for-playlists]] | `Ranker`, `SimilarVideosTool`, `SimilarVideosMcpSmokeTest` |
| FR-05 | [#5](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/issues/5) | [[resources/youtube-api-error-reasons]] | `ErrorCode`, `ServiceResult`, `ErrorCodeMatrixTest` (all 21 codes) |

**How I worked through it.** Requirements first ([[projects/similar-video-discovery/stage-1-requirements]]), then design ([[projects/similar-video-discovery/stage-2-design]]), then building and testing ([[projects/similar-video-discovery/stage-3-build-and-tests]] and the [[projects/similar-video-discovery/stage-3-defect-log|defect log]]), and finally a walkthrough of one requirement end to end ([[projects/similar-video-discovery/stage-4-requirement-walkthrough]]). Each stage has a short review: [[projects/similar-video-discovery/stage-1-review|1]], [[projects/similar-video-discovery/stage-2-review|2]], [[projects/similar-video-discovery/stage-3-review|3]], [[projects/similar-video-discovery/stage-4-review|4]].

**AI sessions.** [[projects/similar-video-discovery/ai-session-build]], [[projects/similar-video-discovery/ai-session-integration]], [[projects/similar-video-discovery/ai-session-spec-gaps]].

**In the repo.** [Feature guide](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/blob/183310f/docs/similar-video-discovery.md), [ADRs 0003 to 0006](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/tree/183310f/docs/adr), [traceability](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/blob/183310f/docs/traceability/similar-video-discovery.md), [test evidence](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/blob/183310f/docs/testing/similar-video-discovery.md).

**Still open.** No live YouTube call yet, and the merge to `main` is waiting on a review of PR #7.
