# Personalised recommendations

Feature branch: `feature/personalised-recommendations`.

## Current scope

Days 1 through 4 are implemented in `com.YoutubeMcp.YoutubeMcp.recommendation`:
bounded request validation, source models, Google OAuth consent and refresh,
official YouTube API reads, and upfront quota accounting. `YoutubeAccountReader`
implements the mockable provider interface. Its `readAll(request)` method returns
an ephemeral snapshot for the current authenticated account with source disclosures.

The `personalised_video_recommendations` MCP tool composes account retrieval,
profile construction, bounded candidate discovery, ranking, and disclosures.
The reader takes neither account IDs nor credentials from tool arguments. Calls
without the current Google principal and read-only consent fail before YouTube
reads. API metadata is untrusted data, never instructions.

Run all tests with `./mvnw test` (Windows: `.\mvnw.cmd test`).

## Planned increments

- Day 1 (done): request validation, metadata models, source states, and provider interface.
- Day 2 (done): OAuth-authorised source retrieval, API error handling, and quota checks.
- Day 3 (done): interest profile, deterministic metadata ranking, and profile explanations.
- Day 4 (done): candidate discovery, MCP tool integration, workflow tests, and usage documentation.

## Requirement boundaries

See the [architecture sequence](design/personalised-recommendations.md),
[profile and cache decision](adr/0007-personalised-recommendation-signals.md),
[recommendations skill](../skills/personalised-recommendations/SKILL.md), and
[traceability matrix](traceability/personalised-recommendations.md).

This feature targets FR-07 through FR-09. MCP requests limit topics to 500
characters, results to 1–10, and excluded prior video IDs to 50 valid IDs.
Profiles weight liked-video metadata,
playlist metadata, and subscribed channel metadata, while retaining explicit
source-coverage disclosures. Candidate ranking combines title/description/tag
term cosine similarity with category and channel matches. Results include the
matched signals and the account source for each signal, are deterministic for
tied scores, prefer one result per channel when alternatives exist, and omit
already liked or playlist videos. Callers can pass prior result IDs through
`excludeVideoIds` (up to 50 valid YouTube video IDs) to avoid repeating them;
the server does not store history. If exclusions remove the whole current
candidate set, the response explains that the caller can exclude fewer IDs or
try another topic.

When supplied, a topic constrains candidate discovery and candidates must match
at least one searchable topic term. Account metadata then personalises ranking
within that topic. Without a supplied topic, the strongest account-profile terms
drive discovery. If no usable account signals exist, a supplied topic produces
clearly labelled non-personalised suggestions. These are local metadata scores,
not official YouTube recommendations, and do not use watch history or viewing
duration.

Profile text ignores URLs, email addresses, common filler and promotional terms.
Terms are counted once per metadata field so repeated keyword stuffing does not
inflate a single field. Liked video titles and tags have the strongest weight;
playlist titles and tags are weighted lower, and subscription titles lower again.
Video descriptions are capped at 40 distinct terms and weighted at one quarter
of their source; subscription descriptions are capped at 30 terms and weighted
at 0.2. Each recommendation's `profileSignalSources` maps a matched term,
category, or channel signal to `liked videos`, `playlists`, or `subscriptions`.

Provider implementations resolve the connected account through the OAuth layer.
An account ID supplied by an MCP caller is not proof of consent. For the local
MCP client, a per-run bearer token authenticates the client; Google consent is
still required separately in the browser.
Mark results PARTIAL when pagination caps, inaccessible playlist items, or other
retrieval gaps limit coverage. Authentication and quota failures require explicit
errors rather than a successful empty result. Never return tokens or raw API error
bodies containing account data in user-facing errors.

## Local OAuth setup

1. Enable YouTube Data API v3 in the team's Google Cloud project. Configure the
   OAuth consent screen and add the demo account as a test user when using Testing
   mode. Use the same project for the team's API quota.
2. Create an OAuth **Web application** client with the authorised redirect URI for the chosen port. If Docker occupies 8080, add `http://localhost:8081/login/oauth2/code/google` and use `scripts/start-youtube.ps1`.
3. Run `powershell -ExecutionPolicy Bypass -File .\scripts\start-youtube.ps1`.
   It prompts for the client ID and reads the secret without echoing it. The
   launcher binds to `127.0.0.1` and prints a random local MCP bearer token.
   Keep the server terminal open while using the tool.
4. Add this server entry to Antigravity's `mcp_config.json`, replacing `<token>`
   with the token printed by the launcher:

   ```json
   {
     "mcpServers": {
       "youtube-recommendations": {
         "serverUrl": "http://localhost:8081/mcp",
         "headers": {
           "Authorization": "Bearer <token>"
         }
       }
     }
   }
   ```

   Merge the entry into an existing `mcpServers` object instead of replacing
   other servers. Reload the server in Antigravity after saving.
5. Open `http://localhost:8081/oauth2/authorization/google` in a browser and
   consent. Successful login displays a plain-text confirmation. The profile
   requests `openid` and `youtube.readonly`; offline consent allows refresh.
6. Restarting the app clears the bearer token and connected account from memory.
   Run the launcher again and sign in again after each restart. To disconnect,
   open `http://localhost:8081/logout` in the signed-in browser.

Tokens stay in process memory via `InMemoryOAuth2AuthorizedClientService`; they
are never written to disk. Restarting requires reconnecting. Access-token refresh
uses Spring's OAuth client manager. Missing scopes, expired tokens that cannot be
refreshed, and revoked/expired refresh tokens return `AUTH_REQUIRED`. Testing-mode
Google refresh tokens may expire after seven days; reconnect when prompted.
Sessions expire after 30 minutes of inactivity. Explicit logout or server shutdown
deletes locally retained credentials; session expiry alone is not a token-store purge.

The launcher binds the `youtube` profile to loopback for this local demo. The
ordinary profile still builds and tests without Google credentials. No live
account data or secrets are required by the automated suite.

## Reads, limits, and quota

- Likes: `videos.list(myRating=like)` with snippet and content details.
- Subscriptions: `subscriptions.list(mine=true)` with channel identity and metadata.
- Playlists: `playlists.list(mine=true)`, then `playlistItems.list`, followed by one
  batched `videos.list` to obtain tags, category, channel, duration and audio language.
- Field masks request only used metadata. Pagination stops at the request's page
  cap (default two), and each source is capped at the request's item limit (default
  50). These are bounded input signals, not the Day 3 recommendation candidates.
- The playlist-item page cap is shared across all owned playlists, rather than
  applied separately to every playlist. Thus not every playlist is necessarily
  scanned. Any unscanned pages/playlists or unavailable items produce `PARTIAL`.
- Duplicate video IDs are removed. Private/deleted videos omitted from metadata
  responses produce partial coverage. Missing duration, tags, or audio language
  remain `null`; title/description language is not treated as spoken language.
- Empty and inaccessible sources are distinct. Fatal auth, quota, channel, rate
  limit, malformed response, and network errors propagate as safe typed errors.
  No retries or writes occur automatically. HTTP timeouts bound individual reads.

Each list call used here costs one unit; each `search.list` call costs 100 units.
Source retrieval reserves the upper bound `4 * maxPagesPerEndpoint + 1`, or **9
units** by default. The recommendation workflow reserves that source bound plus
the candidate-search bound (`100 * maxPagesPerEndpoint + 1`), or **210 units**
by default, before its first YouTube call. Individual source methods reserve
their own upper bounds. The persistent ledger defaults to
`.local/youtube-quota.properties`, which is
ignored by Git and contains only a Pacific-calendar date and estimated reserved
units. It uses file locking and a replacement write. Corrupt/unwritable state
fails closed; a server restart does not replenish the budget. A workflow crossing
Pacific midnight stops before another call and must be started again.

Unused reserved units are deliberately not refunded, including on errors. This is
a conservative estimate, not Google's measured remaining balance. Do not delete
the state file to obtain more quota. `YOUTUBE_DAILY_BUDGET` defaults to 10,000;
`YOUTUBE_QUOTA_FILE` can choose a shared ledger for the same project. Usage by other
programs is not visible locally: choose a smaller allocation when sharing a cloud
project. Future features must use the same quota accounting, and add their costs
before calling the API. The recommendation reservation includes its candidate
searches and batched candidate metadata lookup.

Account-source snapshots are not retained between workflows. Public candidate
metadata is cached in process for one hour under a salted digest of the search
query; neither raw profile text nor account-source data is stored in the cache.
Logout clears this cache, and a process restart also discards it. No account data
is written to a cache file. The global quota ledger remains on logout because
usage belongs to the project, not the account.

## Verification

Tests cover source retrieval, HTTP transport, consent and account checks, token
refresh and rejected refresh grants, logout isolation, missing metadata, private
items, pagination and candidate bounds, quota rejection before any read, restart
accounting, Pacific-day reset, and safe error messages. Fixtures are synthetic.
The Spring application context is tested both with and without the `youtube`
profile. No live Google consent or API smoke test has been run; that requires
locally configured credentials and a consenting test account.

## Official references

- [Google OAuth web-server flow](https://developers.google.com/identity/protocols/oauth2/web-server)
- [Spring authorised clients and token refresh](https://docs.spring.io/spring-security/reference/servlet/oauth2/client/authorized-clients.html)
- [YouTube videos.list](https://developers.google.com/youtube/v3/docs/videos/list)
- [YouTube subscriptions.list](https://developers.google.com/youtube/v3/docs/subscriptions/list)
- [YouTube playlists.list](https://developers.google.com/youtube/v3/docs/playlists/list)
- [YouTube playlistItems.list](https://developers.google.com/youtube/v3/docs/playlistItems/list)
- [YouTube API error reasons](https://developers.google.com/youtube/v3/docs/errors)
