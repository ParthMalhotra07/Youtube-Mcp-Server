---
title: Metadata similarity signals and missing data
requirements: [FR-03, BR-05, NFR-02, TQ-5]
type: research
author: "Codex (AI-assisted draft; team review required)"
date: 2026-11-30
---

# Metadata similarity signals and missing data

## Finding

The similar-video ranker combines text similarity, tag overlap, category, channel, and duration. It omits a signal when either video lacks the data and renormalizes the remaining weights; `coverage` reports how much of the configured signal weight was available.

## Project impact

Preserve the distinction between unknown and a negative match. Keep the score explainable as a configurable metadata heuristic, and do not present it as a measure of user preference or YouTube's recommendation score. Human evaluation against real users remains an open evidence gap.

## Sources

- [ADR 0005 — Similarity method and weights](../../docs/adr/0005-similarity-method-and-weights.md)
- [Similar-video discovery design](../../docs/similar-video-discovery.md)
- [Similarity scorer tests](../../src/test/java/com/YoutubeMcp/YoutubeMcp/similarvideo/SimilarityScorerTest.java)

See [[resources/youtube-candidate-discovery]] and [[projects/personalised-recommendations]].
