---
title: YouTube candidate discovery by search
requirements: [FR-03, BR-04, NFR-03, TQ-5]
type: research
author: "Codex (AI-assisted draft; team review required)"
date: 2026-11-30
---

# YouTube candidate discovery by search

## Finding

The YouTube Data API does not provide a related-videos endpoint for this feature. The implementation builds one search query from a small set of source-title words and tags, retrieves candidate IDs with `search.list`, then batches metadata retrieval. Search results therefore depend on the source metadata and are only candidate discovery, not YouTube's own related-video ranking.

## Project impact

Keep the search count bounded and check the full request budget before making calls. Label results as metadata-based similarity, disclose that candidates may be missed, and URL-encode search terms derived from untrusted metadata.

## Sources

- [ADR 0004 — Candidate discovery by search](../../docs/adr/0004-candidate-discovery-by-search.md)
- [Similar-video discovery design](../../docs/similar-video-discovery.md)
- [Candidate service tests](../../src/test/java/com/YoutubeMcp/YoutubeMcp/similarvideo/CandidateServiceTest.java)

See [[resources/youtube-oauth-and-quota]] and [[resources/metadata-similarity-signals]].
