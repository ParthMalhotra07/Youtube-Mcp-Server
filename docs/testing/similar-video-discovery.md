# Test evidence for similar video discovery

Scope: SRS FR-01 to FR-05 with the NFRs and business rules listed in the [feature traceability](../traceability/similar-video-discovery.md). All automated tests use mocks and synthetic fixtures; none needs a live YouTube key or user data.

## Automated checks

| Area | Method and evidence |
| --- | --- |
| Input validation (FR-01) | Parameterised tests over URL forms, hosts, schemes, lengths, look-alike characters and hostile URLs; malformed input never reaches YouTube or uses quota. |
| Provider and metadata (FR-02) | A mock HTTP server replays recorded-style fixtures; tests cover every field, missing tags and descriptions, unparsable values, every HTTP failure mapping, both forms of Google's error reasons, and the cleaning of hidden characters and over-long text. |
| Candidates and scoring (FR-03) | Hand-computed TF-IDF and cosine values (for example 0.366447), the search query built from the top TF-IDF terms of title and tags, each similarity signal on its own (including recency against a fixed clock), renormalisation when a signal is unknown, a golden ranking, 500 random vectors for range and symmetry, Hindi, Thai, Persian and Chinese text. |
| Result and tool (FR-04) | Service tests for every output field and limit; an integration test of the real service, scorer and tool over an in-memory `FakeYouTubeProvider` loaded from the fixtures; tool tests that every outcome is an MCP result with a `status` of `success` or `failure`; an MCP smoke test that starts the application, lists the tool with its schema and read-only hints, and calls it through the server's tool handler. |
| Failures (FR-05, NFR-Q02) | A negative suite through the full real stack (HTTP client, retry, quota, cache, service, tool) for timeouts, broken connections, rate limiting, outages, malformed JSON, unavailable videos and credential errors, asserting the quota cost of each path; a matrix that produces every one of the 21 error codes. |
| Quota and caching (NFR-P03, NFR-P04) | Budget rejection before any call, every retry charged, a cache hit costs nothing, the 24-hour cache limit. |
| Performance (NFR-P01) | 100 large candidates scored and ranked in about 0.07 s and 200 in about 0.12 s, against a 2 s limit. |
| Security (NFR-SEC01, 02, 05, 06, 07) | Prompt-injection fixtures in every metadata field stay plain data and never trigger a call; the key appears only in the request header for nine kinds of answer, never in a URL, response or log; fixtures are checked for real data. |

Every test step was also checked by deliberately breaking the code in a scratch copy and confirming that tests failed.

## Results on 2026-11-29

| Check | Result |
| --- | --- |
| `bash ./mvnw -B -ntp verify` with `YOUTUBE_API_KEY=test` | **712 tests**: all pass, 9 skipped by design (eight HTTP tests run only when the team's bearer-token security setup is present, see below) |
| Line and branch coverage of the `similarvideo` package (JaCoCo 0.8.14, run separately on 2026-11-28, before the last additions) | 98.7 % of lines, 93.4 % of branches |
| Checkstyle 14.4.0 with `config/checkstyle.xml` from the team's CI | no findings |
| Gitleaks 8.30.1 over all history and all remote branches with the team's `.gitleaksignore` | no leaks; the historical look-alike test values are listed in that file by commit (both the current and the earlier commit hash, since another branch still holds the earlier one) and no longer appear in the code |
| GitHub CI on [PR #7](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/pull/7) | passing |

## Not yet covered

- A live call to YouTube: unit costs, the `x-goog-api-key` header and Google's error reasons are confirmed only against documentation.
- The MCP endpoint over HTTP with the team's bearer token, until the shared transport setup is merged.
- Whether real users agree with the ranking.

[Feature documentation](../similar-video-discovery.md) · [Traceability](../traceability/similar-video-discovery.md)
