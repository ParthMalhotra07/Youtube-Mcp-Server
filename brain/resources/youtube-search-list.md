---
title: YouTube search.list for finding candidate videos
requirements: [FR-03, BR-04]
type: research
author: PARTH-SUTARIA
date: 2026-11-24
---

# YouTube search.list for finding candidate videos

My first assumption was that YouTube would just give me "related videos". It doesn't — or at least not any more. The `relatedToVideoId` option on `search.list` that older blog posts use doesn't seem to be available now, so I had to find candidates another way.

**What search.list actually gives you.** With `type=video` and `part=id` it returns video IDs and nothing else, so every search has to be followed by a `videos.list` batch to get the details. And it costs 100 units — a hundred times a metadata lookup.

**What I did with that.** I build one text query from the source video's title and tags, search once, and then do the similarity scoring myself (FR-03). Because the result is my own calculation and not YouTube's, the output has to say so plainly: it's metadata-based similarity, not YouTube's related videos (BR-04). The query text comes from uploader-written titles and tags, so it gets strictly URL-encoded before it goes anywhere.

I thought about running several searches (title, tags, channel) and merging them. Recall would probably be better, but at 100 units each that's 300+ units a request, which the team's quota can't carry. Searching only by channel or category was the other idea; it's cheap but far too broad.

**Open question.** I'd still like to confirm with a live call that `relatedToVideoId` is really gone.

Source: [search.list reference](https://developers.google.com/youtube/v3/docs/search/list). Related: [[resources/youtube-videos-list]], [[resources/youtube-quota-costs]], [[projects/similar-video-discovery/stage-2-design]].
