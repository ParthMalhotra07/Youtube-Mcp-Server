---
title: Playlist duration and audio-language filtering
requirements: [FR-13, FR-14, FR-15]
type: research
author: ARF9792
date: 2026-11-28
---

# Playlist duration and audio-language filtering

Fetch video duration and audio-language metadata after discovery. YouTube returns duration in ISO 8601 form through `contentDetails.duration`. The `snippet.defaultAudioLanguage` field describes the default audio track. Search's `relevanceLanguage` can still return videos in other languages, so search alone cannot enforce the user's language constraint.

Filter on the actual runtime and, when requested, the declared audio language. A general request such as `en` can accept a more specific tag such as `en-GB`. A specific request needs matching metadata. Missing durations are ineligible, and missing audio language is ineligible when the user specifies a language.

The implemented planner traverses candidate order, skips duplicate IDs and any candidate that exceeds either duration limit, and reports the final runtime and shortfall. This preserves the order supplied by discovery. See [[resources/playlist-confirmation]] and [[projects/engagement-and-playlists]].

Sources: [YouTube video fields](https://developers.google.com/youtube/data/reference/rest/v3/videos) and [YouTube search language parameter](https://developers.google.com/youtube/data/reference/rest/v3/search/list).
