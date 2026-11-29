---
title: Stage 3 review for similar video discovery
requirements: [FR-01, FR-02, FR-03, FR-04, FR-05, SB-2, TQ-8]
type: stage-review
author: PARTH-SUTARIA
date: 2026-11-28
---

# Stage 3 review for similar video discovery

**What worked.** Small steps with a full build after each one meant every failure had a small, findable cause. The tests caught five real bugs, three of them in Hindi, Persian and Thai text I'd never have thought to try by hand. Breaking the code on purpose showed me which tests genuinely protect behaviour. And with the fake provider and the fixture harness, the whole request runs without touching the network.

**What didn't.** There's still no live YouTube call, so real costs, real error reasons and real timeouts are untested. I made the same Mockito mistake on two different days. One test — "search text cannot smuggle a parameter" — proved less than its name suggests, because Spring already encodes `&`. My spaced-commit automation fell over when the laptop slept. And folding late fixes into old commits left five older commits that no longer compile on their own, and broke the CI secret scan twice before I sorted it out.

**What I'd change.** Record one real response with a restricted key and compare it with my fixtures. Search for duplicates whenever I fix a bug. Write the integration test over a fake provider early rather than at the end. And leave pushed history alone; if I really must rewrite it, check anything that names commits by hash first.

See [[projects/similar-video-discovery/stage-3-build-and-tests]], [[projects/similar-video-discovery/stage-3-defect-log]] and [[resources/similar-video-local-verification]]. Next stage: [[projects/similar-video-discovery/stage-4-requirement-walkthrough]].
