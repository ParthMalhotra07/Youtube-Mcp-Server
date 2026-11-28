---
title: YouTube playlist confirmation and recovery
requirements: [FR-13, FR-14, FR-15, FR-16, FR-17, FR-18, NFR-04, NFR-06]
---

# YouTube playlist confirmation and recovery

The MCP client translates the user's request into structured constraints. The server filters candidates using video runtime and YouTube's declared audio language. It shows the target channel, ordered video list, total and shortfall before any write.

The local browser approval page checks the signed-in Google account and the proposal revision. Its explicit approval authorizes one write workflow for that snapshot. Revision changes invalidate approval. Titles from YouTube are displayed as escaped text on the approval page.

The write workflow reserves quota and verifies the target channel. It records create and insert attempts before contacting YouTube. On a retry it checks the existing playlist against the approved order and resumes from the verified prefix. If a request may have succeeded and its result is still absent from the read response, the workflow stops and reports that reconciliation is required.

- [YouTube playlist creation, scopes and quota](https://developers.google.com/youtube/data/reference/rest/v3/playlists/insert)
- [YouTube playlist insertion, scopes and quota](https://developers.google.com/youtube/data/reference/rest/v3/playlistItems/insert)
- [Video duration and audio language fields](https://developers.google.com/youtube/data/reference/rest/v3/videos)
