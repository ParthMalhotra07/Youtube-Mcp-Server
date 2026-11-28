# SimilarVideosTool

Source: [`SimilarVideosTool.java`](../../../src/main/java/com/YoutubeMcp/YoutubeMcp/similarvideo/SimilarVideosTool.java)  
Kind: class  
Requirements: FR-01, FR-05

## What it does

MCP entry point for feature 4.1 (FR-01 to FR-05).

Read-only: it never changes anything on YouTube and needs only the server's API key, no user sign-in. It is marked with the MCP hints read-only, non-destructive, idempotent and open-world (it reads from YouTube). Transport security for `/mcp` (localhost binding and a bearer token) is shared by all tools and set up once for the whole server, not per tool.

**Never throws.** Every response states its outcome in a `status` field. A failure is returned as an MCP tool result with `isError: true` and a JSON body `{"status": "failure", "error": {"code": "...", "message": "..."`}}, which is how MCP expects tool errors to be reported, so the AI client can explain the problem to the user.

## Implementation notes

- The `catch (RuntimeException e)` around the service call is the last line of defence: even a bug in the service must not escape as an exception. It is logged (redacted) and returned as `INTERNAL_ERROR`.
- Every response carries `status`: `"success"` with the result, or `"failure"` with `error.code` and `error.message` and the MCP `isError` flag set.
