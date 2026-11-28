# ADR 0007 — Rank from authorised metadata and cache only public candidates

**Status:** Accepted

## Context

FR-07 through FR-09 require recommendations from an authorised user's likes, playlists, and subscriptions, with coverage disclosures and visible profile signals. YouTube does not expose watch history through the API used here. Repeating candidate searches also consumes substantial quota.

## Decision

Resolve account identity only through OAuth and build an ephemeral profile from account metadata. Rank candidates locally by title, description, tags, category, and channel signals. Return the matched signal and its account source; never describe the result as watch-history-based or as YouTube's own recommendation ranking.

When a caller supplies a topic, use it as a candidate-discovery constraint even
when account metadata is available. Discard candidates that match none of its
searchable terms, then use account signals to personalise ordering within the
topic. Without a topic, account-profile terms drive candidate discovery. This
prevents an unrelated account interest from overriding the caller's explicit
subject while retaining personalisation from authorised metadata.

Cache only public candidate metadata in process for one hour. Salt the query digest, retain no raw query or account-source snapshot, cap cache size, and clear it on logout. Continue reserving the full worst-case workflow quota before the first API call.

## Consequences

Repeated candidate searches can reuse public results without persisting account data. Candidate results may be up to one hour old, while account profiles are rebuilt from current authorised reads. The quota ledger remains conservative on cache hits because workflow reservations are not refunded.

Evidence: [profile-signal research note](../../brain/resources/personalised-recommendations-profile.md), [MCP end-to-end test](../../src/test/java/com/YoutubeMcp/YoutubeMcp/recommendation/RecommendationMcpE2ETests.java), and [cache tests](../../src/test/java/com/YoutubeMcp/YoutubeMcp/recommendation/RecommendationCandidateCacheTests.java).
