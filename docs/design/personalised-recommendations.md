# Personalised recommendations design

This design implements SRS FR-07 through FR-09. It follows the minimum-scope OAuth read path and the official YouTube Data API v3.

```mermaid
sequenceDiagram
    actor User
    participant Client as MCP client
    participant Tool as RecommendationMcpTools
    participant Reader as YoutubeAccountReader
    participant OAuth as Google OAuth
    participant YouTube as YouTube Data API v3
    User->>Client: Request recommendations
    Client->>Tool: personalised_video_recommendations(topic, limits)
    Tool->>Reader: Validate bounded request
    Reader->>Reader: Reserve source and candidate quota
    Reader->>OAuth: Resolve current principal and read-only token
    OAuth-->>Reader: Scoped access token
    Reader->>YouTube: Read likes, subscriptions, playlist metadata
    YouTube-->>Reader: Bounded account sources
    Reader->>Reader: Build profile and source disclosures
    Reader->>YouTube: Search public candidates and fetch metadata
    YouTube-->>Reader: Candidate metadata
    Reader->>Reader: Rank locally and attach profile signals
    Reader-->>Tool: Recommendations and disclosures
    Tool-->>Client: Structured response
```

Account-source snapshots are ephemeral. Public candidate metadata is cached in process for one hour under a salted query digest, and the cache is cleared on logout. The cache does not retain raw profile text. See [ADR 0007](../adr/0007-personalised-recommendation-signals.md) and the [distilled profile note](../../brain/resources/personalised-recommendations-profile.md).
