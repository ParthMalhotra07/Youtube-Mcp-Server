---
title: YouTube provider boundaries and isolated testing
requirements: [SE-6, TQ-5, NFR-02]
type: research
author: "Codex (AI-assisted draft; team review required)"
date: 2026-11-30
---

# YouTube provider boundaries and isolated testing

## Finding

The similar-video feature sends YouTube requests through `YouTubeProvider`; the HTTP implementation is `YouTubeApiProvider`. The cache, retry, and quota layers wrap that provider interface, so service and MCP behavior can be exercised with fakes or a mock HTTP server instead of live credentials.

## Project impact

Keep external API access behind provider interfaces. This lets the automated suite check request mapping, failure handling, sanitization, and quota behavior without contacting YouTube or using account data. The interface remains read-only, which limits the actions that untrusted metadata could trigger.

## Sources

- [ADR 0003 — YouTube provider interface](../../docs/adr/0003-youtube-provider-interface.md)
- [Similar-video discovery test evidence](../../docs/testing/similar-video-discovery.md)
- [Provider tests](../../src/test/java/com/YoutubeMcp/YoutubeMcp/similarvideo/YouTubeApiProviderTest.java)

See [[resources/local-verification-and-ci]] and [[resources/cache-retry-quota-ordering]].
