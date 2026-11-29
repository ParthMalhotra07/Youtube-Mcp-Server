# ADR 0003 — Reach YouTube through a provider interface

**Status:** Implemented on the similar-video discovery branch.

Similar-video discovery reads YouTube metadata, but the daily quota is small and shared, and automated tests must not call the live API (NFR-Q03, SRS TQ-5).

All YouTube access goes through `YouTubeProvider`, which has three read methods: one video, a search for video IDs, and a batch of up to 50 videos. Only `YouTubeApiProvider` uses HTTP. Caching, retry and quota tracking are added as layers that implement the same interface, so callers never change.

Every other part of the feature (candidate search, scoring, the service and the MCP tool) is tested with a fake provider or a mock HTTP server, with no network and no quota. The interface has no write methods, so text in video metadata has nothing it could trigger. The feature keeps its own `VideoMetadata` record because scoring needs the publish date and a `Duration`; merging it with the recommendation feature's record is open.

Evidence: [YouTubeApiProviderTest](../../src/test/java/com/YoutubeMcp/YoutubeMcp/similarvideo/YouTubeApiProviderTest.java), [PromptInjectionTest](../../src/test/java/com/YoutubeMcp/YoutubeMcp/similarvideo/PromptInjectionTest.java). Distilled brain notes: [Design](../../brain/projects/similar-video-discovery/stage-2-design.md), [videos.list](../../brain/resources/youtube-videos-list.md).
