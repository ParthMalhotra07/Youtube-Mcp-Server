---
title: Personalised recommendation profile signals
requirements: [FR-07, FR-08, FR-09, NFR-02, NFR-06]
type: research
author: "Codex (AI-assisted draft; owner review required)"
date: 2026-11-28
---

# Personalised recommendation profile signals

**Source.** The project requirements in [the SRS](../../docs/reference/SE_SRS.pdf), the [recommendations feature guide](../../docs/personalised-recommendations.md), and the corresponding provider, profile-builder, ranker, and MCP-tool implementation.

**What this establishes.** The feature reads likes, playlists, and subscriptions only for the connected OAuth principal. It derives local profile signals from video and channel metadata, discloses empty, inaccessible, and partial sources, and labels topic-only results as non-personalised. A supplied topic constrains candidate discovery; account signals personalise ordering within the topic. It does not receive YouTube watch history or viewing duration. Metadata from YouTube is untrusted input.

**Project effect.** Recommendation provenance should remain visible in the result. Candidate metadata can be cached briefly to reduce repeated public search reads, while OAuth-authorised account snapshots stay ephemeral. The current candidate cache is in-memory, one hour, and cleared on logout. Revisit this boundary if the cache design changes; never persist a user's profile text or account-source snapshot without an approved retention and deletion policy.

**Review status.** AI-assisted draft for the feature owner to verify and accept before treating it as that member's Second Brain contribution.
