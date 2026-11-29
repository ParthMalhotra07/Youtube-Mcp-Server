---
title: YouTube videos.list for video metadata
requirements: [FR-02, FR-03, FR-05, BR-05]
type: research
author: PARTH-SUTARIA
date: 2026-11-22
---

# YouTube videos.list for video metadata

I needed one call for the source video and something cheap for the candidates, so I spent a while on the `videos.list` reference page.

**What I found.** With `part=snippet,contentDetails` you get the title, description, tags, category, channel, publish date and the length as an ISO-8601 string like `PT1H2M3S`. The nice part is that one call takes up to 50 IDs and still costs 1 unit. A `fields` filter keeps the reply small. The surprising part: if a video is private, deleted or just doesn't exist, it is simply missing from `items`. No error, no reason. You can't tell those three cases apart.

**What it meant for the feature.** The source video is one call (FR-02) and all the candidates are one more (FR-03). An empty `items` list has to turn into a clear "video unavailable" message instead of a crash (FR-05). I also decided early that missing tags or an unparsable length stay *unknown*, not empty or zero, because a zero length would look like a real value to the user (BR-05, and NFR-Q06 for what's shown).

I didn't consider fetching candidates one at a time for long — it's 50 times the calls for the same data.

**Still not confirmed.** The `fields` syntax and the 1-unit cost come from the docs. I haven't made a live call yet.

Sources: [videos.list reference](https://developers.google.com/youtube/v3/docs/videos/list), [quota cost table](https://developers.google.com/youtube/v3/determine_quota_cost). See also [[resources/youtube-search-list]] and [[resources/youtube-quota-costs]].
