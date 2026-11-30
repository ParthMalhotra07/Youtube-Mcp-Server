---
title: Personalised recommendations feature
requirements: [FR-07, FR-08, FR-09, NFR-02, NFR-03, NFR-05, NFR-06, TQ-1, TQ-2, TQ-3, TQ-6]
type: project
author: "Codex (AI-assisted draft; Parth review required)"
date: 2026-11-28
---

# Personalised recommendations feature

The `feature/personalised-recommendations` branch implements authorised account-source reads, profile construction, local candidate ranking, and the `personalised_video_recommendations` MCP tool. The feature guide is [here](../../docs/personalised-recommendations.md). Its remaining evidence and open decisions are tracked in the [recommendations traceability matrix](../../docs/traceability/personalised-recommendations.md).

The feature uses OAuth-authorised likes, playlists, and subscriptions, then reports source coverage and the metadata signals that influenced each result. It does not claim access to watch history or viewing duration. The provider interface keeps YouTube reads mockable.

The public candidate cache has a one-hour TTL, retains no raw query or account-source snapshot, and clears on logout. The daily quota ledger still reserves the workflow upper bound before API reads. Tracking is linked to [issue #9](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/issues/9) and [review PR #8](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/pull/8). The live OAuth/MCP demo, team review, and the owner's review of this AI-assisted draft remain pending.

**Draft note.** This note was generated with AI assistance and requires Parth's review, correction, and acceptance before it counts as that member's authored Second Brain contribution.
