---
title: Stage 2 review for similar video discovery
requirements: [FR-03, FR-04, SB-2]
type: stage-review
author: PARTH-SUTARIA
date: 2026-11-26
---

# Stage 2 review for similar video discovery

**What worked.** Putting YouTube behind an interface paid off straight away — almost every test I wrote afterwards runs without HTTP or quota. Writing the cache → retry → quota order as plain classes made it easy to test. And writing each decision down with the options I'd turned down made the later change of weights easy to explain.

**What didn't.** I let the query builder have its own little word splitter instead of reusing the tokenizer. That hid a bug for five days (defect 6 in [[projects/similar-video-discovery/stage-3-defect-log]]). I also didn't design the `status` field or the recency signal at this point; both got bolted on at the end.

**What I'd change.** Pin down the whole output format, error shape included, while designing. Use one tokenizer everywhere from the start. And check the design against the original spec before moving on.

See [[projects/similar-video-discovery/stage-2-design]]. Next stage: [[projects/similar-video-discovery/stage-3-build-and-tests]].
