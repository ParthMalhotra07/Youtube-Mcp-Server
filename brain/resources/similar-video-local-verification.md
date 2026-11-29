---
title: Local verification and CI for similar video discovery
requirements: [SK-02, TQ-5, TQ-7]
type: research
author: PARTH-SUTARIA
date: 2026-11-28
---

# Local verification and CI for similar video discovery

This is the note the `local-check` skill points to. It records how I check the feature on my own machine and what the team's CI checks on every PR.

**Running local-check.** From the repo root: `bash scripts/local-check.sh`. It sets a dummy `YOUTUBE_API_KEY=test`, builds and tests the project, starts the packaged server on a random loopback port, asks `/actuator/health` for its status, and shuts the server down again (SK-02). When I ran it on 28 November the build and tests passed and the server answered `{"status":"UP"}`. The script still printed a failure at the very end — that turned out to be `python3` on Windows being the Microsoft Store stub, not a real problem with the server.

**What CI runs on PR #7.** The team's workflow does the build and the full test suite against mocks and fixtures, Checkstyle, a Gitleaks scan over the *whole* git history, and the validators for every `SKILL.md` and for the brain notes. No test touches the real YouTube API or needs a real key (TQ-5). On 29 November it went green again after two failed runs — `.gitleaksignore` names commits by hash, and my history rewrite had changed those hashes.

**Live checks.** There's a separate weekly live smoke workflow that makes one real YouTube call. My feature hasn't had a live call yet; that's still the biggest gap.

Related: [[projects/similar-video-discovery/stage-3-build-and-tests]], [[projects/similar-video-discovery/stage-3-review]], [PR #7](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/pull/7).
