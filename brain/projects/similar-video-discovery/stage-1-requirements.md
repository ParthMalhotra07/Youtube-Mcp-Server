---
title: Reading the similar video discovery requirements
requirements: [FR-01, FR-02, FR-03, FR-04, FR-05, BR-04, BR-05]
type: project
author: PARTH-SUTARIA
date: 2026-11-21
---

# Reading the similar video discovery requirements

Stage 1, Requirements — part of [[projects/similar-video-discovery/feature-overview]]. Issues [#1](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/issues/1) to [#5](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/issues/5), [PR #7](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/pull/7).

Before touching any code I went through SRS §4.1 and wrote it down in my own words. Mostly so that later I could honestly tell "done" apart from "written".

## What each requirement is really asking

**Take a link or an ID, and check it properly.** Any normal YouTube link — watch, youtu.be, shorts, embed, live — or just the 11-character ID. Anything else gets rejected with a reason, before we spend any quota. I read "validate" strictly: the host has to actually be YouTube (`youtube.com.evil.com` isn't), and only http and https count. That's FR-01.

**Get the source video's public details** — title, description, tags, category, channel, publish date, length — from the official API. If something's missing it stays unknown; I don't make values up. FR-02.

**Find candidates and score them ourselves.** The word that stood out was "locally": the similarity is our calculation, not YouTube's. FR-03.

**Give back a ranked list a person can use** — title, channel, link, length and a score, best first, with a sensible limit. FR-04.

**Fail clearly.** Bad input, private or deleted videos, and API trouble should each get a safe message the user can understand. FR-05.

The non-functional side shaped a lot of decisions: scoring in under 2 seconds (NFR-P01) and an answer within 15 (NFR-P02); not paying twice for the same call (NFR-P03) and checking quota *before* spending it (NFR-P04); no uncontrolled crashes (NFR-Q02); YouTube behind an interface so tests can fake it (NFR-Q03); an unknown length shown as "unavailable", never 0 (NFR-Q06); the key never in a URL, log or response (NFR-SEC01, NFR-SEC02); video text treated as untrusted (NFR-SEC05); no real data in test files (NFR-SEC06); clear messages for credential problems (NFR-SEC07). Plus two business rules: say plainly the results are metadata-based (BR-04), and treat missing data as neither a match nor a mismatch (BR-05).

## Things that weren't clear, and how I read them

- **The similarity weights** are left open in the SRS (TBD-5). I made them a validated setting rather than a magic number, and later switched to the exact values in the feature spec.
- **The minimum score** is also open. I went with 0.05 — enough to drop videos with nothing in common, low enough to keep weak but real matches.
- **What if someone asks for 500 results?** I chose to reject it, not quietly cap it at 50. Silently giving people less than they asked for felt dishonest.
- **Private vs deleted** — the API returns the same empty answer for both, so there's one `VIDEO_UNAVAILABLE` error. I can't tell them apart, so I shouldn't pretend to.
- **Recency** is measured against today, not against the source video's date, because the spec talks about it as a property of the candidate.

## Constraints I noticed early

- There's no related-videos endpoint any more, so this has to be search plus my own scoring ([[resources/youtube-search-list]]). That one constraint drove most of the design.
- Quota: roughly 102 of the team's 10,000 daily units per request ([[resources/youtube-quota-costs]]).
- Private and deleted videos come back empty rather than as errors ([[resources/youtube-videos-list]]).
- Titles and tags are written by strangers and can't be trusted ([[resources/untrusted-video-metadata]]).

Next: [[projects/similar-video-discovery/stage-1-review]], then [[projects/similar-video-discovery/stage-2-design]].
