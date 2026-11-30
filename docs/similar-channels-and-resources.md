# Similar channels, MCP resources, and unified quota accounting

Requirements covered: assignment **FR-2** (Similar Channels), SRS **FR-01** / **FR-02** (discoverable read-only MCP resources), SRS **NFR-03** / assignment **TQ-6** (unified quota accounting).

## 1. Similar Channels (`find_similar_channels`) — Assignment FR-2

Package: `com.YoutubeMcp.YoutubeMcp.similarchannel`.

Given a YouTube channel ID (`UC...`), `@handle`, canonical `/channel/UC...` URL, `/@handle` URL, or legacy `/user/username` URL, `find_similar_channels` returns a ranked list of channels that are similar by their **public metadata**. Because the YouTube Data API v3 has no related-channels endpoint, similarity is computed locally and results are labelled as metadata-based similarity (BR-03).

### Input

| Name | Type | Required | Meaning |
| --- | --- | --- | --- |
| `channelUrlHandleOrId` | string | yes | Channel ID (`UC` + 22 chars), `@handle`, canonical `/channel/UC...` URL, `/@handle` URL, or legacy `/user/username` URL |
| `maxResults` | integer | no | `1` to `50`, default `10`. Values outside this range are rejected with `INVALID_MAX_RESULTS` |

Unsupported legacy URLs (`/c/...` or bare vanity paths) cannot be resolved via the official API and fail with `UNSUPPORTED_URL`, instructing the caller to supply an `@handle` or canonical `/channel/` URL.

### API workflow and similarity scoring

1. **Seed resolution:** [`channels.list`](https://developers.google.com/youtube/data/reference/rest/v3/channels/list) with `id`, `forHandle`, or `forUsername` (`part=snippet,topicDetails,statistics`, 1 quota unit).
2. **Candidate discovery:** `search.list` with `type=channel` and `maxResults=50` using normalized terms from the seed title, topics, and description fallback (100 local ledger units).
3. **Candidate metadata fetch:** Batched `channels.list` (`id=...`, up to 50 IDs per batch, 1 unit).
4. **Sanitization & scoring:** `ChannelMetadataSanitizer` strips control/invisible characters and bounds lengths (NFR-06). `ChannelSimilarityScorer` reuses `TextNormalizer`, `TfIdfVectorizer`, and `CosineSimilarity`, combining:
   - Text cosine similarity over title (2×), description (1×), and topic labels (1.5×): weight `0.55`
   - Topic category Jaccard overlap: weight `0.25`
   - Same country: weight `0.10`
   - Same default language: weight `0.10`
   Missing signals are omitted and remaining weights are renormalized (never treated as matches or mismatches).
5. **Filtering & tie-breaking:** Excludes the seed channel, deduplicates candidates by channel ID, sorts descending by score and ascending by channel ID for determinism.

### Output & errors

- Success (`isError: false`): `seedChannelId`, `seedChannelTitle`, `seedChannelUrl`, `results` (`rank`, `channelId`, `title`, `url`, `similarityScore`, `coverage`), `notices`, `method`, `disclaimer`, `untrustedFields`, `untrustedContentNotice`.
- Errors (`isError: true`): `{"error": {"code": "...", "message": "..."}}` (`EMPTY_INPUT`, `INPUT_TOO_LONG`, `UNSUPPORTED_URL`, `INVALID_CHANNEL_ID`, `INVALID_HANDLE`, `CHANNEL_UNAVAILABLE`, `QUOTA_BUDGET_EXCEEDED`, `QUOTA_EXCEEDED`, `RATE_LIMITED`, `API_KEY_INVALID`, `API_KEY_RESTRICTED`, `API_NOT_ENABLED`, `AUTHENTICATION_FAILED`, `ACCESS_DENIED`, `BAD_REQUEST`, `UPSTREAM_UNAVAILABLE`, `NETWORK_ERROR`, `INVALID_RESPONSE`, `INVALID_MAX_RESULTS`, `RESPONSE_TIMEOUT`, `INTERNAL_ERROR`).

---

## 2. Read-Only MCP Resources — SRS FR-01 & FR-02

Package: `com.YoutubeMcp.YoutubeMcp.resources` (`ServerInfoResources`) and `PlaylistMcpTools`.

| Resource URI / Template | Access | API Calls | Purpose |
| --- | --- | --- | --- |
| `youtube://capabilities` | Public (MCP bearer only) | 0 | Inspects the running Spring configuration and lists active tools and resources, plus whether each requires OAuth authorization or snapshot-bound user approval. |
| `youtube://quota` | Public (MCP bearer only) | 0 | Reports configured `dailyBudget`, `estimatedUsedToday`, `activeReservations`, `remainingEstimate`, and Pacific reset zone (`America/Los_Angeles`), explicitly labelled as local estimates (`isLocalEstimate: true`). |
| `youtube://playlist-proposals/{proposalId}` | Owner-only (`youtube` profile) | 0 | Existing owner-restricted playlist proposal read in `PlaylistMcpTools`. |

Resource reads make **zero YouTube API calls** and expose **no credentials or private account data**.

---

## 3. Unified Quota Accounting — SRS NFR-03 & Assignment TQ-6

All features share one `DailyQuotaBudget` accounting source (persisted in `.local/youtube-quota.properties` when the `youtube` profile is active, or in memory otherwise), wrapped by `QuotaTracker` for discovery (`similarvideo` and `similarchannel`) and injected directly into `YoutubeAccountReader` and `PlaylistWorkflow`:

- **Upfront workflow reservation:** `DailyQuotaBudget.reserveWorkflow(estimatedUnits)` (and `QuotaTracker.beginWorkflow(...)`) holds the bounded workflow's worst-case estimate (`306` for similar videos/channels including two possible retries per call, `210` for recommendations, `10` for engagement, `2`/`202` for playlist preview, `1 + reconcile + 50 + 50*N` for playlist write) before the first YouTube call. Any over-budget workflow is rejected before its first API call.
- **No double-counting:** Provider calls (`QuotaTrackingProvider`, `QuotaTrackingChannelProvider`, `YoutubeAccountReader.ReadSession`, `PlaylistWorkflow`) draw from the active workflow reservation rather than charging on top of it.
- **Retries & cache hits:** Retry layers (`RetryingYouTubeProvider`, `RetryingChannelProvider`) sit outside the quota tracking provider layer, so every attempt that actually reaches YouTube is accounted for. Cache layers (`CachingYouTubeProvider`, `CachingChannelProvider`, `RecommendationCandidateCache`) sit outermost, so cache hits never touch YouTube and release unused reservation units when the workflow closes.
- **Configurable limits:** `youtube.workflow.max-candidates` defaults to 50 and `youtube.workflow.max-pages` defaults to 2. Set lower limits with `YOUTUBE_WORKFLOW_MAXCANDIDATES` and `YOUTUBE_WORKFLOW_MAXPAGES`, or by setting the Spring property names directly. Public discovery uses one page. Quota reservations use the workflow limits.
- **YouTube Data API v3 endpoint costs & buckets:**
  - Read endpoints (`videos.list`, `channels.list`, `subscriptions.list`, `playlists.list`, `playlistItems.list`, `videoCategories.list`): **1 unit/call** from the project daily pool (default 10,000 units/day, midnight Pacific reset).
  - Write endpoints (`playlists.insert`, `playlistItems.insert`): **50 units/call** from the project daily pool.
  - `search.list`: conservatively weighted at **100 units/call** in the local 10,000-unit ledger. Note: [Google’s current quota documentation](https://developers.google.com/youtube/data/determine_quota_cost) lists a separate default **100 calls/day** bucket for `search.list`; weighting each `search.list` call at 100 out of 10,000 aligns with a 100-search/day cap under default configuration. Verify exact project limits in Google Cloud Console (`APIs & Services -> YouTube Data API v3 -> Quotas & System Limits`).

