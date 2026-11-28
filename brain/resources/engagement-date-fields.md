---
title: YouTube engagement date fields
requirements: [FR-11, FR-12]
type: research
author: ARF9792
date: 2026-11-28
---

# YouTube engagement date fields

A video's `snippet.publishedAt` gives its publication date. A playlist item's `snippet.publishedAt` gives the date that particular item was added to the playlist. The same item's `contentDetails.videoPublishedAt` describes the underlying video. Keep these fields separate when retrieving provider data.

The engagement report groups the selected dates by UTC day and compares two inclusive periods. If the selected date is missing or invalid, omit that record from the date-based count and include it in the excluded count. A video dated November 1 and added to two playlists on November 2 contributes one publication on November 1 and two playlist additions on November 2.

These API fields support publication and playlist activity reporting. The project excludes watch history and does not infer dates for watches or likes. See [[resources/engagement-source-coverage]] and [[projects/engagement-and-playlists]].

Sources: [YouTube video fields](https://developers.google.com/youtube/data/reference/rest/v3/videos) and [YouTube playlist item fields](https://developers.google.com/youtube/data/reference/rest/v3/playlistItems).
