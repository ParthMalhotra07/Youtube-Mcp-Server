# Submission and demo

[Issue #13](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/issues/13) tracks team review, credentialed acceptance, and release.

## Delivery plan

| Stage | Evidence | Team action |
| --- | --- | --- |
| Requirements | [SRS and assignment](reference/README.md), [requirements crosswalk](traceability/README.md), [Obsidian vault](../brain/index.md) | Confirm authorship of recommendations research with its owner. |
| Design | [System overview and diagrams](design/system.md), [decision records](adr/), per-feature designs and tool contracts | Review the resolved runtime, transport, OAuth, storage and scoring choices. |
| Testing and CI | [Offline CI](ci-and-testing.md), [end-to-end MCP suite](../src/test/java/com/YoutubeMcp/YoutubeMcp/AllFeaturesSystemTest.java), [defect log](../brain/projects/similar-video-discovery/stage-3-defect-log.md), [integration review](../brain/projects/submission-stage-review.md) | Review logged results. Configure the scheduled smoke API key in GitHub Actions and confirm a live run. |
| Review | Live workflow below, peer-reviewed PRs, [changelog](../CHANGELOG.md) | Obtain a teammate's review for each change, merge the reviewed integration, repeat the demo, and tag the reviewed commit on `main`. |

The integration includes the original authors and commits from [PR #7](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/pull/7), [PR #8](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/pull/8), [PR #10](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/pull/10), [PR #11](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/pull/11) and [PR #12](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/pull/12). Review the integration changes and check how each source PR will be closed or merged before updating the default branch.

## Skill evaluations

| Skill | Offline evaluation on the integrated candidate | Live review |
| --- | --- | --- |
| `brain-ingest` | Compared the three repository PDFs and the official quota reference. Recorded the scope crosswalk and quota decision with citations. | Show the source and distilled note. |
| `brain-refine` | Reconciled both vault logs, indexed teammates' project and research notes, and ran the link and schema validator. | Open `brain/` as an Obsidian vault and show the linked notes. |
| `brain-query` | Traced FR-15 from the SRS to the confirmation note, ADR, implementation and regression test. Follow the walkthrough below. | Run the same query in the agent during review. |
| `local-check` | See the [integration review](../brain/projects/submission-stage-review.md) for the build, tests, startup and health-fetch results. | Run on the demo machine. |
| `video-to-playlist` | `FeaturesMcpTests.videoToPlaylistUsesRankedCandidatesAndRequiresBrowserApproval` follows the actual MCP discovery, proposal, and write calls. It uses fixture YouTube data and synthetic approval. It verifies the exact candidate handoff, audio-language exclusion, no write before approval, output URL and duration/shortfall. | Use the agent skill with a team-approved Google account. |
| `personalised-recommendations` | The [MCP recommendation suite](../src/test/java/com/YoutubeMcp/YoutubeMcp/recommendation/RecommendationMcpE2ETests.java) exercises tool calls with synthetic account signals and source disclosures. | Demonstrate with Google OAuth consent. |

## Live demo

Use the [server startup instructions](../README.md#run-locally). Use one Google Cloud project for the API key and OAuth client. Keep all credentials local. A YouTube channel and the documented write scope are required for step 5. Use a team-approved test account and approve the private test playlist in the browser before calling the write tool.

1. Read `youtube://capabilities` and `youtube://quota`. Call `find_similar_videos` with a public seed video. Show ranked results and their metadata basis.
2. Call `find_similar_channels` with a public channel handle. Show the source, ranked channels and scores.
3. Connect Google in the browser. Ask `personalised_video_recommendations` for one learning topic. Explain which authorised sources contributed to ranking.
4. Call `analyze_youtube_engagement` with two ordered, non-overlapping periods. Show categories, durations, publication dates, playlist-addition dates and source coverage.
5. Run `video-to-playlist` on a public seed. Show the ranked candidates and the constraint-bound preview. Demonstrate that creation fails before approval. Approve the current preview in the browser, then create the private playlist and show its URL, duration and shortfall.
6. Run `local-check`. Then use `brain-query` for “How does FR-15 prevent unapproved playlist writes?” Follow the [confirmation note](../brain/resources/playlist-confirmation.md), [ADR 0002](adr/0002-playlist-confirmation-and-recovery.md), [PlaylistWorkflow.write](../src/main/java/com/YoutubeMcp/YoutubeMcp/playlist/PlaylistWorkflow.java), and the [MCP feature tests](../src/test/java/com/YoutubeMcp/YoutubeMcp/playlist/FeaturesMcpTests.java).

Record pass/fail and the tested commit in the vault log. Omit tokens, personal account data and private playlist URLs from committed evidence. Create the final release tag and date the changelog after team review and live acceptance.
