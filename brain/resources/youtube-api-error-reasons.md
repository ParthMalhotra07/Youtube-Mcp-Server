---
title: Mapping YouTube API failures to clear errors
requirements: [FR-01, FR-05]
type: research
author: PARTH-SUTARIA
date: 2026-11-22
---

# Mapping YouTube API failures to clear errors

FR-05 asks for clear errors, so I needed to know what YouTube actually sends back when things go wrong.

**What I found.** An error has an HTTP status and a "reason", which can sit in `error.errors[].reason` or in `error.details[].reason` depending on the error. The reason is the useful part: a 403 alone could mean the quota is used up, the key is bad, the key is restricted or the API is switched off. And, as with `videos.list`, private or deleted videos aren't errors at all — they just come back empty.

**How I mapped it.** When there's a reason, it wins over the status. I ended up with 21 fixed error codes — for example `INVALID_VIDEO_ID`, `VIDEO_UNAVAILABLE`, `QUOTA_EXCEEDED`, `RATE_LIMITED`, `API_KEY_INVALID`, `UPSTREAM_UNAVAILABLE`, `NETWORK_ERROR`, `QUOTA_BUDGET_EXCEEDED` and `RESPONSE_TIMEOUT`. The messages are fixed text; they never repeat the user's input, a URL, a response body or a key. Bad input is rejected before any call is made (FR-01). If an error body isn't even JSON, I fall back to the status code. 429 and 5xx get two retries; everything else fails straight away.

Sources: [YouTube API errors](https://developers.google.com/youtube/v3/docs/errors), [Google's error format](https://cloud.google.com/apis/design/errors). Related: [[resources/youtube-api-key-handling]], [[projects/similar-video-discovery/stage-3-build-and-tests]].
