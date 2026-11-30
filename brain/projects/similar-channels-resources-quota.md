---
title: Similar channels, read-only MCP resources, and unified quota accounting
requirements: [FR-01, FR-02, FR-03, NFR-02, NFR-03, NFR-06, NFR-07, TQ-6, BR-01, BR-03]
type: project
author: "Codex (AI-assisted draft; team review required)"
date: 2026-11-29
---

# Similar channels, read-only MCP resources, and unified quota accounting

Completed integration work on branch `feature/remaining-requirements` combining `feature/engagement-analysis` and `feature/similar-video-discovery`:

1. **Similar Channels (assignment FR-2):** Added `find_similar_channels` supporting `UC...` IDs, `@handle`, `/channel/` URLs, and `/@handle` URLs, with clear error guidance for unresolvable `/c/` or `/user/` URLs. Resolves seed via `channels.list`, discovers candidates via `search.list?type=channel`, batch-fetches metadata via `channels.list`, sanitizes untrusted text, scores locally via TF-IDF + topic Jaccard + country/language, excludes seed, deduplicates, and breaks ties deterministically.
2. **Read-only MCP resources (SRS FR-01, FR-02):** Added `youtube://capabilities` (reflecting the running profile's tools/resources and auth/approval rules) and `youtube://quota` (reporting local estimates for budget, usage, reservations, and remaining balance). Both make zero YouTube API calls and expose no credentials or private account data. Preserved `youtube://playlist-proposals/{proposalId}`.
3. **Unified quota accounting (SRS NFR-03, TQ-6):** Unified `QuotaTracker` and `DailyQuotaBudget` onto one shared ledger per Google Cloud project (`DailyQuotaBudget.WorkflowReservation`), holding bounded workflow estimates upfront, settling actual API calls (including retries) without double-counting, and releasing unused holds on cache hits. Verified YouTube Data API v3 endpoint costs and noted the dedicated 100 calls/day `search.list` quota bucket in Google's current documentation; live Google Cloud Console verification remains an integration check with live credentials.

See [[resources/youtube-oauth-and-quota]], [feature documentation](../../docs/similar-channels-and-resources.md), and [traceability](../../docs/traceability/similar-channels-and-resources.md).

