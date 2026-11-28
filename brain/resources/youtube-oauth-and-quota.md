---
title: YouTube OAuth consent and playlist quota
requirements: [FR-17, FR-18, NFR-03, NFR-05, TQ-6]
type: research
author: ARF9792
date: 2026-11-28
---

# YouTube OAuth consent and playlist quota

The engagement workflow uses read consent. Playlist creation and item insertion require a write-capable OAuth scope. The project defaults to read-only consent and supports `youtube.force-ssl` when the team explicitly enables playlist writes for the demo. The authenticated Google subject and connected YouTube channel bind the request to its owner.

Google lists a cost of 50 units for each playlist creation and each item insertion. A first attempt for three videos therefore budgets 200 units for writes, plus the channel check. Retries can also require reads to reconcile the playlist before another write. Reserve the estimated upper bound before contacting YouTube and share an accounting budget for calls made under the same Google project.

Keep credentials out of commits and test fixtures. The test suite uses synthetic tokens and a mocked YouTube transport. See [[resources/playlist-confirmation]] and [[projects/engagement-and-playlists]].

Sources: [Google OAuth 2.0](https://developers.google.com/identity/protocols/oauth2), [YouTube playlist creation](https://developers.google.com/youtube/data/reference/rest/v3/playlists/insert), [playlist item insertion](https://developers.google.com/youtube/data/reference/rest/v3/playlistItems/insert), and [quota costs](https://developers.google.com/youtube/data/determine_quota_cost).
