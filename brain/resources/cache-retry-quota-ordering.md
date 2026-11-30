---
title: Cache, retry, and quota ordering
requirements: [NFR-03, TQ-6, TQ-5]
type: research
author: "Codex (AI-assisted draft; team review required)"
date: 2026-11-30
---

# Cache, retry, and quota ordering

## Finding

For similar-video requests, caching sits outside retry, which sits outside quota tracking. A cache hit does not call YouTube or consume request quota. Each retry that reaches YouTube passes through quota accounting and is charged before the call. The workflow also reserves its estimated total cost before starting.

## Project impact

Keep these wrappers in an explicit order and cover the interactions together: cache hit, retry attempt, budget exhaustion, and upstream failure. API unit costs and project-specific quota limits still need live confirmation against the team's Google Cloud project.

## Sources

- [ADR 0006 — Caching and retry](../../docs/adr/0006-caching-and-retry.md)
- [Similar-video discovery test evidence](../../docs/testing/similar-video-discovery.md)
- [Unified quota accounting design](../../docs/similar-channels-and-resources.md)

See [[resources/youtube-provider-boundaries]] and [[resources/youtube-oauth-and-quota]].
