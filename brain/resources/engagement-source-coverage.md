---
title: Scope and coverage of engagement sources
requirements: [FR-10, FR-12, NFR-02, NFR-07]
type: research
author: ARF9792
date: 2026-11-28
---

# Scope and coverage of engagement sources

The authorized likes query uses `videos.list` with `myRating=like`. Playlist retrieval starts with owned playlists and their playlist items. Subscriptions identify channels, so the feature reports their coverage separately from counts of videos by channel, category, and duration.

Deduplicate video IDs for the video summary. Preserve each playlist entry for addition trends. When a video belongs to a playlist but the video metadata is unavailable, preserve the entry date if present and disclose the missing metadata. A successfully empty source, an inaccessible source, and a partial sample have different meanings and must remain distinct.

The report describes the retrieved sample. Pagination limits and inaccessible records can prevent it from covering the whole account. See [[resources/engagement-date-fields]] and [[projects/engagement-and-playlists]].

Sources: [YouTube videos list](https://developers.google.com/youtube/data/reference/rest/v3/videos/list), [playlists list](https://developers.google.com/youtube/data/reference/rest/v3/playlists/list), and [subscriptions list](https://developers.google.com/youtube/data/reference/rest/v3/subscriptions/list).
