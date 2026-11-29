---
title: YouTube quota costs for one similar-video request
requirements: [FR-03]
type: research
author: PARTH-SUTARIA
date: 2026-11-24
---

# YouTube quota costs for one similar-video request

This one changed how I thought about the whole design. The project gets 10,000 units a day, and that's shared by everyone on the team. `videos.list` is 1 unit for up to 50 IDs; `search.list` is 100. A retry is a new call, so it costs again.

Adding it up for one request: 1 for the source video, 100 for the search, 1 for one batch of up to 50 candidates — about **102 units**. That means the whole team gets fewer than 100 real requests a day between us.

Three decisions came straight out of that:
- check the full cost *before* making any call, and refuse cleanly if the budget can't cover it (NFR-P04);
- charge every call, retries included, so the count stays honest;
- cache answers so asking about the same video again costs nothing (NFR-P03).

It's also why none of my tests talk to the real API.

**What I'm unsure about.** I'm assuming the daily reset is midnight Pacific time. The costs and the reset are from the documentation only — no live call has confirmed them yet.

Sources: [quota cost table](https://developers.google.com/youtube/v3/determine_quota_cost), [quota and compliance](https://developers.google.com/youtube/v3/guides/quota_and_compliance_audits). Related: [[resources/youtube-search-list]], [[resources/caching-and-retry-for-youtube-calls]], [[projects/similar-video-discovery/stage-2-design]].
