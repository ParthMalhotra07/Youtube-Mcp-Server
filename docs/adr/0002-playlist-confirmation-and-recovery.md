# ADR 0002 — Bind approval to an immutable playlist preview

**Status:** Implemented on the engagement feature branch.

FR-15–18 require explicit approval, invalidation after a preview change, and safe recovery after a failed write. Video titles and descriptions are untrusted while the server is responsible for the playlist mutation.

Persist an owner-bound proposal with the ordered preview, revision and expiration. Obtain approval in a signed-in browser with CSRF protection. The MCP write tool accepts the approved reference and verifies the active channel and write scope before mutation.

Persist the create attempt, returned playlist ID and insertion progress as writes proceed. On retry, read the playlist and compare its ordered prefix with the approved snapshot. Stop for reconciliation if the outcome of an earlier request remains unknown. A tool-only confirmation flag would leave the server without a user-authenticated approval event. Immediate replay after a lost response can duplicate writes.

This design adds a browser step and local proposal state. It supports the project's single-server local demo and keeps credential tokens in memory.

Evidence: [Playlist confirmation and recovery](../../brain/resources/playlist-confirmation.md), [OAuth and quota research](../../brain/resources/youtube-oauth-and-quota.md), and [FeaturesMcpTests](../../src/test/java/com/YoutubeMcp/YoutubeMcp/playlist/FeaturesMcpTests.java).
