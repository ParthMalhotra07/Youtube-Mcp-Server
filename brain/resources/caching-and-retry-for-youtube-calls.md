---
title: Caching and retrying YouTube calls
requirements: [FR-02, FR-03]
type: research
author: PARTH-SUTARIA
date: 2026-11-27
---

# Caching and retrying YouTube calls

With only about 100 requests a day for the whole team, I didn't want anyone paying twice for the same video, and I wanted short YouTube hiccups not to fail a request.

**What I read.** Google recommends retrying 429 and 5xx responses with exponential backoff plus a bit of random jitter, so lots of clients don't all retry at the same instant. For caching, Caffeine was the obvious choice: in-memory, expiry after write, a size limit, and it already comes with Spring Boot.

**What I built.** Three thin wrappers around the real API client, and the order is the whole point: cache on the outside, then retry, then the quota tracker. A cache hit never reaches the quota tracker, so it's free (NFR-P03). Retry sits outside the quota tracker, so every retry is charged — or refused if the budget's gone (NFR-P04). Only `RATE_LIMITED` and `UPSTREAM_UNAVAILABLE` are retried, at most twice, waiting about 250 ms and then 500 ms with jitter (NFR-Q02). Answers are cached for 6 hours (24 at the most), "unavailable" for 30 minutes, and failures never.

I did look at Spring's `@Cacheable` and `@Retryable`. They'd have been less code, but they hide the order inside proxy configuration, and I wanted that order visible and testable.

**A trade-off I accepted.** The 102-unit check runs before every request, even one that would be served entirely from the cache. So near the end of a day a cached request can be refused. Not ideal, but simple and safe.

Sources: [Google on exponential backoff](https://cloud.google.com/storage/docs/retry-strategy#exponential-backoff), [Caffeine wiki](https://github.com/ben-manes/caffeine/wiki). Related: [[resources/youtube-quota-costs]], [[projects/similar-video-discovery/stage-2-design]].
