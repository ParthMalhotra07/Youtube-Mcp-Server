---
name: local-check
description: Verify that a local YouTube MCP checkout builds, passes its tests, starts, and answers a read-only request.
---

# Check the YouTube MCP server locally

**Input** is a repository checkout with Java 21. **Output** is the status of the build, tests, startup, and read-only fetch, plus the log location.

From the repository root run `bash scripts/local-check.sh` on Linux/macOS or `powershell -ExecutionPolicy Bypass -File .\scripts\local-check.ps1` on Windows. Both scripts use an isolated loopback port, check the packaged server's health endpoint, and shut down that server when done. Record each step's result and the first useful failure details from the logs. When the user also requests a product demo, use their configured MCP client to run a read-only tool and report that result separately.

Use the [distilled verification note](../../brain/resources/local-verification-and-ci.md) for the evidence needed by SK-02 and TQ-5.
