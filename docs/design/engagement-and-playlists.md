# Design for engagement analysis and playlist creation

These workflows implement SRS §§4.3–4.4, FR-10–18, and the playlist proposal resource in FR-03. The application uses Java 21, Spring Boot, Spring AI MCP over Streamable HTTP, and the official YouTube Data API v3. The client translates a natural-language request into tool arguments. [Setup and tool reference](../engagement-and-playlists.md)

## Engagement analysis

```mermaid
sequenceDiagram
    actor User
    participant Client as MCP client
    participant Tool as EngagementMcpTools
    participant Reader as YoutubeAccountReader
    participant YouTube as YouTube Data API
    User->>Client: Compare two date ranges
    Client->>Tool: analyze_youtube_engagement
    Tool->>Reader: Validate UTC periods and request report
    Reader->>Reader: Resolve OAuth account and reserve quota
    Reader->>YouTube: Fetch likes, playlist entries, subscriptions and metadata
    YouTube-->>Reader: Bounded source data
    Reader->>Reader: Deduplicate videos and aggregate explicit dates
    Reader-->>Tool: Summary, comparisons and source coverage
    Tool-->>Client: Structured engagement report
```

Count a video once for channel, category, and duration statistics. Retain each playlist entry when counting additions. Subscriptions describe channels and appear separately. Periods use inclusive UTC dates. Missing dates are counted as exclusions, and coverage distinguishes complete, empty, inaccessible, and partial sources. See [ADR 0001](../adr/0001-engagement-date-basis.md).

## Playlist creation

```mermaid
sequenceDiagram
    actor User
    participant Client as MCP client
    participant Service as PlaylistWorkflow
    participant Browser as Local approval page
    participant Store as PlaylistProposals
    participant YouTube as YouTube Data API
    User->>Client: Provide topic and duration or language constraints
    Client->>Service: propose_youtube_playlist
    Service->>YouTube: Read ranked candidates and metadata
    Service->>Store: Save owner, revision and ordered preview
    Service-->>Client: Preview and approval link
    User->>Browser: Review and approve exact preview
    Browser->>Store: Verify user, CSRF and revision before approval
    Client->>Service: create_confirmed_youtube_playlist
    Service->>Store: Verify approved revision and save write progress
    Service->>YouTube: Create private playlist and insert videos in order
    YouTube-->>Service: Playlist ID and insert results
    Service->>Store: Update stored progress
    Service-->>Client: URL and per-video status
```

The proposal holds the OAuth subject and target channel, an ID and revision, expiration, the immutable preview, and write progress. The state file stores the playlist ID and attempt status. OAuth tokens stay in memory. The browser approval page requires a Google session and CSRF token. The MCP creation tool verifies write scope and the target channel before mutation. A changed revision needs fresh approval. See [ADR 0002](../adr/0002-playlist-confirmation-and-recovery.md).

## Provider boundary and failure handling

The workflows share the recommendations branch's mockable YouTube transport and quota ledger. They reserve the estimated workflow cost before the first YouTube request. On a retry, playlist recovery checks the real playlist against the approved prefix and resumes at the first confirmed missing item. An uncertain create or insert stays in reconciliation until YouTube confirms its result. The [traceability matrix](../traceability/engagement-and-playlists.md) maps the requirements to tests and research notes.
