# ADR 0001 — Use explicit YouTube dates for engagement trends

**Status:** Implemented on the engagement feature branch.

Likes, subscriptions, and playlists provide bounded account metadata. For FR-11 and FR-12, a comparison needs a known event date and a way to disclose records with missing dates.

Count publications from the video timestamp and playlist additions from the playlist item timestamp. Group timestamps into UTC calendar days. Keep separate counts for missing dates and label each result with its date basis. Deduplicate video IDs for publication and metadata summaries while retaining individual playlist entries for addition counts.

A single date field would lose the distinction between original publication and a user's playlist activity. The chosen design permits both comparisons and exposes incomplete data. It requires retaining the playlist entry date when loading video metadata.

Evidence: [Engagement date fields](../../brain/resources/engagement-date-fields.md), [source coverage](../../brain/resources/engagement-source-coverage.md), and [EngagementTrendsTests](../../src/test/java/com/YoutubeMcp/YoutubeMcp/engagement/EngagementTrendsTests.java).
