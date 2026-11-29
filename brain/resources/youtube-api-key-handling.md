---
title: Handling the YouTube API key safely
requirements: [FR-02, FR-05]
type: research
author: PARTH-SUTARIA
date: 2026-11-22
---

# Handling the YouTube API key safely

**What I looked up.** Google accepts the API key either as a `key=` URL parameter or in an `x-goog-api-key` header. Keys can be locked down to the YouTube Data API and to known IP addresses in the Cloud console. When something's wrong you get a reason like `keyInvalid`, `keyExpired`, `API_KEY_SERVICE_BLOCKED` or `accessNotConfigured`.

**What I decided.** The key comes from the `YOUTUBE_API_KEY` environment variable and only ever travels in the header. URLs have a habit of ending up in logs, error messages and proxies; headers mostly don't (NFR-SEC01). If the key is missing the server won't start at all — I'd rather find out at startup than from the first user. Log lines go through `LogRedaction` (NFR-SEC02). Each key problem gets its own error code, so whoever runs the server can tell a wrong key from a restricted one or a disabled API (FR-05, NFR-SEC07).

I also put the key behind a small `YouTubeCredentials` interface that's asked on every request. API keys don't change, but OAuth tokens do, and later features will need them.

**Keeping keys out of git.** Only `.env.example` is committed. Test strings that *look* like keys are built at runtime, because the team's CI secret scan rightly flags anything key-shaped. And I don't paste keys into AI tools.

**Not verified yet.** That Google actually accepts the header for our project — still waiting on a live call.

Sources: [Google API keys](https://cloud.google.com/docs/authentication/api-keys), [YouTube API errors](https://developers.google.com/youtube/v3/docs/errors). Related: [[resources/youtube-api-error-reasons]], [[areas/similar-video-quality-and-security]].
