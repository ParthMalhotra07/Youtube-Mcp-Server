---
title: Stage 1 review for similar video discovery
requirements: [FR-01, FR-02, FR-03, FR-04, FR-05, SB-2]
type: stage-review
author: PARTH-SUTARIA
date: 2026-11-25
---

# Stage 1 review for similar video discovery

**What worked.** Writing every requirement out in plain words made the acceptance checks obvious — "reject, don't clamp" for `maxResults` came straight out of that. Looking at my teammate's branch early stopped me clashing with their package; I kept mine as `similarvideo` with its own `VideoMetadata`. And working the TF-IDF example by hand gave me a number I could test the code against.

**What didn't.** I treated the quota costs and the key header as settled facts when really they came from the docs and from memory. Nothing has confirmed them with a live call. I also didn't ask for the exact weights from the spec at the start, so I invented my own and had to change them at the very end.

**What I'd do differently.** Get a restricted API key on day one and make a single live call before designing around it. And put each open question into a GitHub issue with its requirement ID instead of leaving it in my notes.

See [[projects/similar-video-discovery/stage-1-requirements]] and the research linked from [[projects/similar-video-discovery/feature-overview]]. Next stage: [[projects/similar-video-discovery/stage-2-design]].
