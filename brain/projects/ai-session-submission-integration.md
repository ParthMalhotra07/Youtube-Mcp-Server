---
title: AI-assisted submission integration
requirements: [SB-2, SB-5, SE-5, NFR-03, TQ-6, TQ-7]
type: ai-session
author: ARF9792
date: 2026-11-30
---

# AI-assisted submission integration

**Goal.** Combine the latest feature branches, preserve team authorship, and check the product and coursework artifacts against the submitted PDFs.

**What worked.** Applying the newer discovery changes on top of the prior integrated snapshot preserved both rewriting histories and both teams' quota changes. A single supported SRS crosswalk clarified discovery and MCP resource requirements. The fixture-backed product skill flow exercised the same tools that the agent uses.

**What failed and changed.** The rewritten discovery branch added a scorer configuration input that two quota tests still omitted. Updated the test fixtures and reserved retry capacity before first dispatch. Spring Security's asynchronous redispatch also lost the request's bearer authentication, so the MCP filter now authenticates those dispatches and keeps the Google browser session separate. The previously skipped Educational Search placeholder had no requirement in any submitted PDF and was removed from the test class.

**Outcome.** Review the integration, [submission guide](../../docs/submission.md), and [[projects/submission-stage-review]] with the team before tagging.
