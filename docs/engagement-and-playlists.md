# Engagement analysis and playlist creation

## Run locally

Use Java 21 and the Maven wrapper. Enable YouTube Data API v3 on the team's Google Cloud project. Use a Web application OAuth client with `http://localhost:8080/login/oauth2/code/google` as an authorized redirect URI. Use an account with a YouTube channel and add it as a test user if Google consent is in Testing mode.

Set `GOOGLE_CLIENT_ID` and `GOOGLE_CLIENT_SECRET` in your environment and generate a local MCP token. For an engagement-only demo, omit `YOUTUBE_GOOGLE_SCOPES` to use read-only consent. For the playlist demo, request the YouTube write scope:

```sh
export YOUTUBE_MCP_TOKEN="$(openssl rand -hex 32)"
export YOUTUBE_GOOGLE_SCOPES='openid,https://www.googleapis.com/auth/youtube.force-ssl'
bash ./mvnw -Dspring-boot.run.profiles=youtube spring-boot:run
```

Open `http://localhost:8080/oauth2/authorization/google` and consent. Point the MCP client to `http://localhost:8080/mcp` using Streamable HTTP and the `Authorization: Bearer <YOUTUBE_MCP_TOKEN>` header. Use the same port for the server, client, and Google redirect URI. Keep the signed-in browser open for playlist approval.

## MCP workflow

| Entry point | Inputs and result |
|---|---|
| `analyze_youtube_engagement` | `earlierStart`, `earlierEnd`, `laterStart`, and `laterEnd` are inclusive UTC dates in `YYYY-MM-DD`. Returns the channel, category and duration summary, both date trends, subscription coverage, and excluded undated counts. |
| `propose_youtube_playlist` | `title`, `topic`, `targetDurationSeconds`, `maxVideoDurationSeconds`, and optional `preferredLanguage`. Optional ranked `candidateIds` reuse another tool's results. Returns the private playlist preview, its revision, the approval URL, and an owner-only resource URI. To edit, pass `replacesProposalId` and `replacesRevision`. |
| `youtube://playlist-proposals/{proposalId}` | Read the current preview for the connected account. Approval happens on the signed-in browser page. |
| `create_confirmed_youtube_playlist` | Takes `proposalId` and `revision` after the user has approved in the browser. Returns status, any playlist URL, the failed step if applicable, and per-video outcomes. |

Channel, category and duration totals count each retrieved video once. Addition trends count playlist entries individually. Publications use the video's timestamp and additions use the playlist item's timestamp. The report describes only the retrieved sample. Source coverage distinguishes partial reads and inaccessible sources from successful empty results. Subscriptions are listed separately because their channels are not video records.

The preview selects candidates in rank order while enforcing both duration limits and the requested audio language. New playlists are private. A rejected or stale preview cannot start a write. When a request fails partway, reuse the same approved reference to continue. The server checks the playlist's current order before inserting more videos. If a create or insert may have happened but its result is still unverified, the server reports `RECONCILIATION_REQUIRED`. Check the existing playlist or rerun the same reference later.

Proposal data and write progress are stored locally at `.local/youtube-playlist-proposals.json` and expire after 30 minutes by default. Expired proposals are removed when accessed or when a new proposal is created. Signing out deletes the principal's proposals. OAuth tokens use the team's in-memory authorized-client store. Run one local server per proposal-state file.

## Verification and demo

Run `bash ./mvnw test`. `FeaturesMcpTests` runs a real Streamable HTTP MCP client against the server using synthetic account credentials and a mocked YouTube transport. It checks date-based engagement reporting, approval and stale revisions, partial-write recovery, write scope, and the owner-only proposal resource. The seed-video step of [video-to-playlist](../skills/video-to-playlist/SKILL.md) uses `find_similar_videos` from the similar-video discovery branch. For a live demo of the full skill, run the integrated branches with the team’s `YOUTUBE_API_KEY` as well as the OAuth settings above.

For the viva, show an engagement report with publication and addition counts, then propose a playlist, approve it in the browser, and create it from the MCP client. Explain how the saved revision and playlist prefix protect against stale approval and duplicate inserts.

## MCP argument examples

Pass structured arguments through the connected MCP client. Engagement uses four ISO calendar dates and groups them in UTC.

```json
{
  "earlierStart": "2026-11-01",
  "earlierEnd": "2026-11-07",
  "laterStart": "2026-11-08",
  "laterEnd": "2026-11-14"
}
```

A playlist preview accepts a title and topic, with duration limits in seconds. This example requests 30 minutes total with each video capped at eight minutes.

```json
{
  "title": "Java collections study session",
  "topic": "Java collections tutorials",
  "targetDurationSeconds": 1800,
  "maxVideoDurationSeconds": 480,
  "preferredLanguage": "en"
}
```

An approval link corresponds to a proposal ID and revision. The write tool accepts those two fields as `proposalId` and `revision`. Read the result's `status`, `playlistUrl`, `failedStep`, and `videos` fields to report completion, partial progress, or the need to reconcile a write. For changes to a preview, pass both `replacesProposalId` and `replacesRevision` to the proposal tool and obtain approval for the updated preview.

[Design and ADRs](design/engagement-and-playlists.md) · [Requirement traceability](traceability/engagement-and-playlists.md) · [Test and skill evidence](testing/engagement-and-playlists.md)
