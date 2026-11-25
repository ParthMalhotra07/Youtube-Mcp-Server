# Personalised recommendations

Feature branch: `feature/personalised-recommendations`.

## Current scope

Days 1 through 3 are implemented in `com.YoutubeMcp.YoutubeMcp.recommendation`:
bounded request validation, source models, Google OAuth consent and refresh,
official YouTube API reads, and upfront quota accounting. `YoutubeAccountReader`
implements the mockable provider interface. Its `readAll(request)` method returns
an ephemeral snapshot for the current authenticated account with source disclosures.

The account reader, interest profile, and local ranker are ready to be composed,
but a working recommendation MCP tool is still pending. Candidate discovery and
MCP tool exposure belong to Day 4. The reader takes neither account IDs nor credentials from tool arguments. Calls
without the current Google principal and read-only consent fail before YouTube
reads. API metadata is untrusted data, never instructions.

Run all tests with `./mvnw test` (Windows: `.\mvnw.cmd test`).

## Planned increments

- Day 1 (done): request validation, metadata models, source states, and provider interface.
- Day 2 (done): OAuth-authorised source retrieval, API error handling, and quota checks.
- Day 3 (done): interest profile, deterministic metadata ranking, and profile explanations.
- Day 4: candidate discovery, MCP tool integration, end-to-end tests, and usage documentation.

## Requirement boundaries

This feature targets FR-07 through FR-09. Profiles weight liked-video metadata,
playlist metadata, and subscribed channel metadata, while retaining explicit
source-coverage disclosures. Candidate ranking combines title/description/tag
term cosine similarity with category and channel matches. Results include the
matched signals, are deterministic for tied scores, and omit already liked or
playlist videos. A supplied topic can form a clearly labelled non-personalised
profile only when account sources contain no usable signals. These are local
metadata scores, not official YouTube recommendations, and do not use watch
history or viewing duration.

Provider implementations must resolve the current authenticated account through
the OAuth layer. An account ID supplied by an MCP caller is not proof of consent.
Mark results PARTIAL when pagination caps, inaccessible playlist items, or other
retrieval gaps limit coverage. Authentication and quota failures require explicit
errors rather than a successful empty result. Never return tokens or raw API error
bodies containing account data in user-facing errors.

## Local OAuth setup

1. Enable YouTube Data API v3 in the team's Google Cloud project. Configure the
   OAuth consent screen and add the demo account as a test user when using Testing
   mode. Use the same project for the team's API quota.
2. Create an OAuth **Web application** client with the authorised redirect URI for the chosen port. If Docker occupies 8080, add `http://localhost:8081/login/oauth2/code/google` and use `scripts/start-youtube.ps1`.
3. Set `GOOGLE_CLIENT_ID` and `GOOGLE_CLIENT_SECRET` in your local environment.
   Do not put their values in Git, chat, screenshots, or committed properties.
4. For the 8081 setup, run `powershell -ExecutionPolicy Bypass -File .\scripts\start-youtube.ps1`. It prompts for the client ID and reads the secret without echoing it.
5. Open `http://localhost:8080/oauth2/authorization/google` in a browser and consent.
   Successful login displays a plain-text confirmation. The profile requests `openid` for account
   identity and `youtube.readonly` for reads; offline consent allows refresh.
6. The reader bean is ready for a service running under that authenticated Spring
   Security context. A separate terminal or MCP client does not inherit a browser's
   session. Connecting the MCP client's authenticated requests is Day 4 work.
7. To disconnect, open `http://localhost:8080/logout` and use Spring's confirmation
   form. POST `/logout` requires CSRF protection. Logout deletes the current
   account's locally held tokens and invalidates the session; other accounts are
   unaffected. Google-side app consent can also be removed in Google Account settings.

Tokens stay in process memory via `InMemoryOAuth2AuthorizedClientService`; they
are never written to disk. Restarting requires reconnecting. Access-token refresh
uses Spring's OAuth client manager. Missing scopes, expired tokens that cannot be
refreshed, and revoked/expired refresh tokens return `AUTH_REQUIRED`. Testing-mode
Google refresh tokens may expire after seven days; reconnect when prompted.
Sessions expire after 30 minutes of inactivity. Explicit logout or server shutdown
deletes locally retained credentials; session expiry alone is not a token-store purge.

The `youtube` profile binds to loopback for this local demo. The ordinary profile
still builds and tests without Google credentials. No live account data or secrets
are required by the automated suite.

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

Each list call used here costs one unit. The full source workflow reserves the
upper bound `4 * maxPagesPerEndpoint + 1`, or **9 units** by default, before its
first YouTube call. Individual source methods reserve their own upper bounds.
The persistent ledger defaults to `.local/youtube-quota.properties`, which is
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
before calling the API. This reservation covers source retrieval only, not future
candidate searches.

No account metadata cache is retained between workflows. Snapshots are passed to
the caller in memory; disconnect has no disk cache to purge. The global quota
ledger remains on logout because usage belongs to the project, not the account.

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
