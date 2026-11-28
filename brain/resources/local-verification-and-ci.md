---
title: Local verification and continuous integration
requirements: [SK-02, TQ-5, TQ-7, TQ-8]
type: research
author: ARF9792
date: 2026-11-28
---

# Local verification and continuous integration

The course separates repeatable automated checks from live YouTube verification. Pull requests can use synthetic credentials and mocked responses while still exercising the application and its MCP HTTP transport. Keep Maven's test result XML for review so requirements can cite the test and run.

The `local-check` skill checks packaging, tests, server startup and a read-only fetch. Run `bash scripts/local-check.sh` on Linux/macOS or `powershell -ExecutionPolicy Bypass -File .\scripts\local-check.ps1` on Windows. Use a disposable loopback port and shut down the server on exit. The health response checks local startup and routing. Actual YouTube OAuth and data availability require a separate product check in the chosen MCP client.

Run the live API smoke workflow separately from PR checks. The scheduled read uses one public video category request with a one-unit budget. The private playlist creation flow is demonstrated on a consenting test account through its approval screen.

Sources: course *AI-Assisted SDLC and Workflow*, §§3–5, [GitHub Actions scheduled events](https://docs.github.com/en/actions/reference/workflows-and-actions/events-that-trigger-workflows#schedule), and [YouTube video category list quota](https://developers.google.com/youtube/data/reference/rest/v3/videoCategories/list).

See [[areas/knowledge-base-maintenance]] and [[projects/engagement-and-playlists]].
