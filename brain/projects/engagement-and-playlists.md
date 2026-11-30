---
title: Engagement analysis and playlist creation
requirements: [FR-03, FR-10, FR-11, FR-12, FR-13, FR-14, FR-15, FR-16, FR-17, FR-18, SK-01]
type: project
author: ARF9792
date: 2026-11-28
---

# Engagement analysis and playlist creation

Owner: Abdul Farooqui (`ARF9792`). This note tracks SRS §4.3 and §4.4.

| Requirements | Research | Implementation and evidence |
| --- | --- | --- |
| FR-10–12 | [[resources/engagement-date-fields]], [[resources/engagement-source-coverage]] | The [engagement MCP tool](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/blob/0ab7e60/src/main/java/com/YoutubeMcp/YoutubeMcp/engagement/EngagementMcpTools.java) reports video summaries and comparisons by explicit date basis. |
| FR-13–14 | [[resources/playlist-constraint-filtering]] | The [playlist planner and unit tests](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/commit/b46d125) check limits, language, order, and shortfall. |
| FR-03, FR-15–18 | [[resources/playlist-confirmation]], [[resources/youtube-oauth-and-quota]] | The [feature integration commit](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/commit/331e32d) and [mocked MCP tests](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/blob/0ab7e60/src/test/java/com/YoutubeMcp/YoutubeMcp/playlist/FeaturesMcpTests.java) cover owner checks, stale approvals, partial writes, and safe retries. |
| SK-01 | [[resources/playlist-confirmation]] | The [video-to-playlist skill](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/blob/0ab7e60/skills/video-to-playlist/SKILL.md) uses the team's similar-video tool as input to the playlist workflow. |

**Review:** [Feature PR #11](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/pull/11) is open. Feature issues and the live MCP demonstration with the team's demo account are pending. The full product skill also needs a run with the discovery tool in the same server. See [[projects/ai-session-feature-integration]] for the prior test runs.

[Design and ADRs](../../docs/design/engagement-and-playlists.md) · [Requirement traceability](../../docs/traceability/engagement-and-playlists.md) · [Automated test and live verification evidence](../../docs/testing/engagement-and-playlists.md)
