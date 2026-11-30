# System design and SRS implementation decisions

The [submitted SRS and project statement](../reference/README.md) remain the source for requirement IDs. This implementation addendum records the resolved Appendix B decisions and includes Similar Channels from assignment FR-2. [Traceability](../traceability/README.md) maps both sets of IDs.

## Components

```mermaid
flowchart LR
  Client[MCP client] -->|Streamable HTTP on loopback| MCP[Spring AI tools and resources]
  Browser[Local browser] -->|Google sign-in and CSRF-protected approval| OAuth[Spring Security]
  MCP --> Discovery[Video and channel discovery]
  MCP --> Account[Recommendations and engagement]
  MCP --> Playlist[Playlist preview and write]
  MCP --> Ledger[Local quota ledger]
  OAuth --> Account
  OAuth --> Playlist
  Discovery --> Public[API-key providers and public caches]
  Account --> Private[OAuth YouTube provider]
  Playlist --> Private
  Public --> API[Official YouTube Data API v3]
  Private --> API
  Public --> Ledger
  Private --> Ledger
  Playlist --> Proposals[Local proposal and progress store]
```

## Data and approval

```mermaid
sequenceDiagram
  participant Client as MCP client
  participant Server as MCP server
  participant Browser as Google-connected browser
  participant API as YouTube Data API
  Client->>Server: Propose playlist with constraints
  Server->>API: Resolve owner and eligible candidates
  Server-->>Client: Immutable preview and approval link
  Browser->>Server: Approve the owner-bound revision
  Client->>Server: Create using proposal ID and revision
  Server->>Server: Validate approval and reserve quota
  Server->>API: Create private playlist and insert approved videos
  Server-->>Client: Playlist URL and step outcomes
```

The [playlist ADR](../adr/0002-playlist-confirmation-and-recovery.md) describes approval invalidation, partial writes and retry reconciliation. The [feature design](engagement-and-playlists.md) includes the proposal state model.

| SRS item | Implementation decision |
| --- | --- |
| TBD-1 Runtime | Java 21, Maven Wrapper, Spring Boot, Spring AI MCP server. |
| TBD-2 MCP transport and demo | Streamable HTTP over loopback. Use an MCP client that can send a bearer header, such as the documented Antigravity configuration. The automated tests use the MCP Java SDK over HTTP. |
| TBD-3 OAuth | Google OAuth Web application in the team's YouTube Data API v3 project. Use `openid` and `youtube.readonly` for read-only flows, and `openid` and `youtube.force-ssl` when demonstrating playlist writes. Register the chosen localhost callback and use a team-approved test account. |
| TBD-4 Storage | OAuth tokens stay in process memory and are discarded on restart. Disconnect removes the authorized client and the account's proposals, and clears the recommendation candidate cache. Discovery caches and recommendation candidate metadata expire within 24 hours. The OAuth profile saves the local quota ledger and active approval/progress records under `.local/` by default. See [OAuth and recovery details](../engagement-and-playlists.md). |
| TBD-5 Similarity | Discovery is bounded to 50 candidates by default and scores available signals. Deployments can lower candidate and pagination limits. See the [video similarity ADR](../adr/0005-similarity-method-and-weights.md) and [channel ranking guide](../similar-channels-and-resources.md). |

See [the Second Brain maintenance and evidence notes](../../brain/index.md) and [the integration delivery plan](../submission.md).
