---
title: Securing the MCP endpoint shared by all tools
requirements: [FR-04]
type: research
author: PARTH-SUTARIA
date: 2026-11-28
---

# Securing the MCP endpoint shared by all tools

When I merged in the team's setup I went through how `/mcp` itself is protected, because my tool lives behind it too.

**How the team does it.** Security is set up once for the whole server: it only listens on `127.0.0.1`, and a `McpBearerTokenFilter` wants the token from `YOUTUBE_MCP_TOKEN`. Tools that need someone's Google account refuse politely — with a message about connecting Google — if no account is linked.

**What that means for my tool.** `find_similar_videos` only needs the server's API key, no user sign-in, so I didn't add anything of my own on top; it relies on the shared setup. My cross-feature tests check three things: my tool works with just an API key, no response ever contains a secret, and the account tools refuse cleanly. One of those tests originally assumed every teammate's tool was present and failed with "Unknown tool" when one wasn't — now it only calls tools the server actually lists.

Sources: the team's [CI and Second Brain setup](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/tree/docs/second-brain-setup), [MCP security best practices](https://modelcontextprotocol.io/specification/draft/basic/security_best_practices). Related: [[resources/youtube-api-key-handling]], [[projects/similar-video-discovery/ai-session-integration]].
