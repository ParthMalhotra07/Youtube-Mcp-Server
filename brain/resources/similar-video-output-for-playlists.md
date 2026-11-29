---
title: What the video-to-playlist skill needs from similar videos
requirements: [FR-04, FR-05, BR-04, SK-01]
type: research
author: PARTH-SUTARIA
date: 2026-11-29
---

# What the video-to-playlist skill needs from similar videos

The team's video-to-playlist skill takes my `find_similar_videos` results and feeds them into `propose_youtube_playlist`, which shows the user a preview they have to approve before anything gets written (SK-01). I read the skill to make sure my output gives it what it needs.

**What it relies on.**
- `status` — `"success"` or `"failure"`. On failure there's also `isError: true` with `error.code` and `error.message` (FR-05). I only added `status` on 29 November, after noticing the skill had nothing simple to check.
- `items[].videoId` goes in as `candidateIds`, at most 50 — which lines up with my `maxResults` limit of 1 to 50 (FR-04).
- `items[].rank` for order; title, channel, URL, `durationText` and `similarityScore` for what the user sees.
- `untrustedFields` names the titles and channel names. Those must be shown as plain text and never treated as instructions.
- `disclaimer` makes clear it's metadata-based and not YouTube's related videos (BR-04); `notices` explain an empty or short list.

One practical point for the skill: each call costs about 102 units, so it shouldn't loop over lots of source videos without telling the user.

Sources: [video-to-playlist skill](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/blob/0ab7e60/skills/video-to-playlist/SKILL.md), [my output contract](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/blob/183310f/docs/similar-video-discovery.md). Related: [[resources/mcp-tools-in-spring-boot]].
