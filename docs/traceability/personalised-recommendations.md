# Traceability for personalised recommendations

Owner: Parth Malhotra. The issue and PR references below must be replaced with the team's real GitHub records before submission.

| Requirement | Issue | PR | Test evidence | Supporting skill | Brain note |
| --- | --- | --- | --- | --- | --- |
| FR-07 — Read consented likes, subscriptions, and playlists with source disclosures | Pending | Pending | [MCP end-to-end test](../../src/test/java/com/YoutubeMcp/YoutubeMcp/recommendation/RecommendationMcpE2ETests.java) and [reader tests](../../src/test/java/com/YoutubeMcp/YoutubeMcp/recommendation/YoutubeAccountReaderTests.java) | [personalised-recommendations](../../skills/personalised-recommendations/SKILL.md) | [Profile signals](../../brain/resources/personalised-recommendations-profile.md) |
| FR-08 — Build a disclosed, partial-aware profile or labelled topic suggestions | Pending | Pending | [profile builder tests](../../src/test/java/com/YoutubeMcp/YoutubeMcp/recommendation/InterestProfileBuilderTests.java) and [MCP end-to-end test](../../src/test/java/com/YoutubeMcp/YoutubeMcp/recommendation/RecommendationMcpE2ETests.java) | [personalised-recommendations](../../skills/personalised-recommendations/SKILL.md) | [Feature note](../../brain/projects/personalised-recommendations.md) |
| FR-09 — Return ranked metadata and profile signals without watch-history claims | Pending | Pending | [ranker tests](../../src/test/java/com/YoutubeMcp/YoutubeMcp/recommendation/RecommendationRankerTests.java) and [MCP end-to-end test](../../src/test/java/com/YoutubeMcp/YoutubeMcp/recommendation/RecommendationMcpE2ETests.java) | [personalised-recommendations](../../skills/personalised-recommendations/SKILL.md) | [Profile signals](../../brain/resources/personalised-recommendations-profile.md) |
| NFR-02 — Bound metadata-cache lifetime | Pending | Pending | [candidate cache tests](../../src/test/java/com/YoutubeMcp/YoutubeMcp/recommendation/RecommendationCandidateCacheTests.java) | [personalised-recommendations](../../skills/personalised-recommendations/SKILL.md) | [Profile signals](../../brain/resources/personalised-recommendations-profile.md) |
| NFR-03 / TQ-6 — Reserve quota before YouTube calls | Pending | Pending | [quota budget tests](../../src/test/java/com/YoutubeMcp/YoutubeMcp/recommendation/DailyQuotaBudgetTests.java) and [reader tests](../../src/test/java/com/YoutubeMcp/YoutubeMcp/recommendation/YoutubeAccountReaderTests.java) | [local-check](../../skills/local-check/SKILL.md) | [OAuth and quota](../../brain/resources/youtube-oauth-and-quota.md) |
| NFR-05 / NFR-06 — Protect OAuth and validate untrusted input | Pending | Pending | [OAuth tests](../../src/test/java/com/YoutubeMcp/YoutubeMcp/recommendation/YoutubeOAuthConfigurationTests.java), [token tests](../../src/test/java/com/YoutubeMcp/YoutubeMcp/recommendation/GoogleYoutubeTokenSourceTests.java), and [tool validation tests](../../src/test/java/com/YoutubeMcp/YoutubeMcp/recommendation/RecommendationMcpToolsTests.java) | [personalised-recommendations](../../skills/personalised-recommendations/SKILL.md) | [Feature note](../../brain/projects/personalised-recommendations.md) |

## Delivery plan

1. Complete automated provider, profile, ranking, OAuth, quota, and MCP transport checks.
2. Link the GitHub issue and reviewed PR, and record the owner's review of the AI-assisted brain-note draft.
3. Run `local-check` and the recommendation workflow with the team's consenting demo account; record live results without credentials or real account data.
4. Human-review and merge only after CI passes. Record the stage review and skill evaluation in the Second Brain.
