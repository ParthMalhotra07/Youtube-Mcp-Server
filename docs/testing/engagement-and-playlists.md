# Test evidence for engagement and playlists

Scope: SRS FR-03 and FR-10–18, with NFR-03 through NFR-07. The full requirement mapping is in [feature traceability](../traceability/engagement-and-playlists.md).

## Automated checks

| Requirement area | Method and evidence |
| --- | --- |
| Engagement data and periods | Unit tests cover ranking, duration boundaries, duplicate inputs, missing metadata, missing dates, source status, and invalid comparison periods. An HTTP MCP test verifies the report using synthetic likes and playlist records. |
| Playlist filtering | Unit tests cover both duration limits, requested audio language, unknown metadata, order, duplicates, and shortfall. An HTTP MCP test verifies that seeded candidates retain their supplied order. |
| Explicit approval | An HTTP MCP test checks refusal before approval, owner-only access, CSRF protection, literal display of untrusted titles, and invalidation after a preview edit. Unit tests cover expiry, cancellation, and reload of persisted progress. |
| Writes and failures | Mocked HTTP MCP tests cover missing Google authorization, missing YouTube channel, read-only consent, partial insertion, and ambiguous outcomes. A quota test verifies rejection before any provider call. A transport test verifies the official HTTPS write endpoint and bearer header. |

Run `bash ./mvnw -B -ntp verify`. The feature checkout passed **84 tests** on 2026-11-28 after adding MCP regressions for missing Google authorization and for an account with no YouTube channel. After integrating the current recommendations branch, **93 tests passed** on the feature branch. A temporary merge with the discovery branch reported **796 tests, zero failures, and two skips**. These automated checks use synthetic credentials and mocked YouTube responses. Maven writes Surefire XML to `target/surefire-reports`.

## Skill evidence

| Skill | Result |
| --- | --- |
| `local-check` | Passed on the feature checkout. Maven packaged the server, the suite passed, a packaged server started on loopback, and a read-only health request returned `UP`. |
| `brain-ingest`, `brain-refine`, and `brain-query` | The [run log](../../brain/log.md) records note intake, filing and an FR-15 trace. The validators passed for the note metadata, wikilinks and skill frontmatter. |
| `video-to-playlist` | Skill metadata, the ranked-candidate preview, and approved writes passed their automated checks. The full agent-driven run depends on the integrated similar-video tool and a live demo account. |

## Defects and regressions

| Defect | Verification |
| --- | --- |
| A temporary merge with discovery failed Spring test startup because two contexts expected an API key. | [Commit `0ab7e60`](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/commit/0ab7e60) provides a synthetic test value. The temporary merged tree passed 657 tests after that fix. |
| A successful write can be unverified when YouTube times out before returning the response. Replaying the operation could duplicate the playlist or its items. | [FeaturesMcpTests](../../src/test/java/com/YoutubeMcp/YoutubeMcp/playlist/FeaturesMcpTests.java) tests uncertain creation and insertion. The retry verifies the existing playlist and advances only after reconciliation. |

## Live acceptance still pending

Run both features in the agreed MCP client with the team's demo account. Record the date, tested commit, client, whether each acceptance case passed, and any remaining issue. For engagement, compare two valid periods and check the source-coverage indicators. For playlists, verify that the preview waits for browser approval, then open the resulting private playlist and check order, duration, and language constraints. Run the full `video-to-playlist` skill against the integrated deployment. Keep screenshots and logs free of credentials and real account data intended to remain private.
