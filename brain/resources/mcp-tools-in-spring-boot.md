---
title: Exposing an MCP tool from Spring Boot
requirements: [FR-04, FR-05]
type: research
author: PARTH-SUTARIA
date: 2026-11-27
---

# Exposing an MCP tool from Spring Boot

Before writing the tool I wanted to know how Spring AI turns a Java method into something an AI client can call, and how errors are supposed to come back.

**What I learned.** You put `@McpTool` on a method of a Spring component and `@McpToolParam` on its parameters, and the JSON input schema is generated for you. The annotation can also mark the tool read-only, non-destructive, idempotent and open-world. The bit that mattered most: MCP expects a failing tool to return a *normal* result with `isError: true` and a message, not to throw. That way the client can actually tell the user what went wrong.

**How I used it.** `find_similar_videos` is a single `@McpTool` method that never throws. Every answer has a `status`; failures also carry `isError: true`, an error code and a fixed message (FR-04, FR-05). It's marked read-only because it never changes anything on YouTube.

**What tripped me up.** Most examples online used older annotation packages, and nothing compiled. I ended up running `javap` on the actual jar to find the right one, `org.springframework.ai.mcp.annotation`. Later my smoke test broke because in MCP SDK 2.0 the input schema comes back as a plain `Map`, not a schema object.

Sources: [MCP tools](https://modelcontextprotocol.io/docs/concepts/tools), [Spring AI MCP server](https://docs.spring.io/spring-ai/reference/api/mcp/mcp-server-boot-starter-docs.html). Related: [[resources/similar-video-output-for-playlists]], [[projects/similar-video-discovery/stage-2-design]].
