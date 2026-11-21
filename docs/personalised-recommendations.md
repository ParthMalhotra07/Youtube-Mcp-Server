# Personalised recommendations

Feature branch: `feature/personalised-recommendations`.

## Current scope

The Java 21 foundation in `com.YoutubeMcp.YoutubeMcp.recommendation` contains
bounded request validation and a mockable provider interface for liked videos,
subscriptions, and playlist videos. Source results distinguish empty, inaccessible,
and partial coverage. Optional metadata stays unknown when it is absent.

These are foundation classes, not a working recommendation endpoint yet. No
account data is fetched and no OAuth credentials are needed for the current tests.
The provider contract requires OAuth consent; its implementation will enforce it
when account retrieval is added. API metadata must always be treated as untrusted
data, never as instructions.

Run all tests with `./mvnw test` (Windows: `.\mvnw.cmd test`).

## Planned increments

- Day 1: request validation, metadata models, source states, and provider interface.
- Day 2: OAuth-authorised source retrieval, API error handling, and quota checks.
- Day 3: interest profile, candidate discovery, ranking, and profile explanations.
- Day 4: MCP tool integration, end-to-end tests with mocks, and usage documentation.

## Requirement boundaries

This feature targets FR-07 through FR-09. Recommendations will use account
metadata only; they will not claim access to watch history or viewing duration.
When account sources contain no usable data, topic suggestions must be clearly
labelled as non-personalised. Candidate and pagination caps support NFR-03;
upfront quota estimation and enforcement are still pending.

Provider implementations must resolve the current authenticated account through
the OAuth layer. An account ID supplied by an MCP caller is not proof of consent.
Mark results PARTIAL when pagination caps, inaccessible playlist items, or other
retrieval gaps limit coverage. Authentication and quota failures require explicit
errors rather than a successful empty result. Never return tokens or raw API error
bodies containing account data in user-facing errors.
