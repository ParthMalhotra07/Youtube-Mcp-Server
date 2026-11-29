---
title: AI session for building similar video discovery
requirements: [FR-01, FR-02, FR-03, FR-04, FR-05]
type: ai-session
author: PARTH-SUTARIA
date: 2026-11-28
---

# AI session for building similar video discovery

**Goal.** Build the feature from an empty package to a tested MCP tool with Claude Code, one small step at a time — logic first, then security, then error handling, then tests — with each step reviewed and committed on its own.

**How I prompted, and why.** I started by giving it everything at once: the SRS, the task plan and the project brief, with "start the plan". After that my prompts were short, like "do step 3 now", because the plan already held the detail and I wanted to spend my effort reviewing what came back rather than writing long instructions. At one point I said "commit step 2 now" because I wanted the key-in-header change in before the error handling built on top of it. Later I asked for every commit to be plain, under my name only, with no requirement IDs or AI lines in the messages — I wanted the history to read like ordinary engineering work.

**What worked.** Reading the code before running it caught a crash in cosine similarity that no test had found yet. Asking for a "break the code" check after every test step showed me which tests really mattered. And because YouTube sat behind an interface, most tests could be written without the network.

**What went wrong.** The scheduled commits broke whenever my laptop went to sleep. One of the mutation checks didn't compile, so it quietly tested nothing. The same Mockito re-stubbing mistake happened on two different days. And the query builder from day 3 had its own copy of the tokenizer, which kept two bugs alive after I'd fixed them elsewhere.

**What I kept and what I changed.** I kept the URI-plus-allowlist parser and the cache → retry → quota order. I changed `maxResults` from silently clamping to rejecting, and swapped a fixed key header for a per-request credentials interceptor so OAuth can slot in later. I also insisted every real defect gets a regression test.

**Outcome.** 36 step commits, eight defects fixed with tests, and the feature up for review on [PR #7](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/pull/7). More in [[projects/similar-video-discovery/stage-3-build-and-tests]] and [[projects/similar-video-discovery/stage-3-defect-log]].
