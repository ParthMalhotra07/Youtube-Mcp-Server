---
title: Quality and security practice for similar video discovery
requirements: [FR-02, FR-05, TQ-8]
type: area
author: PARTH-SUTARIA
date: 2026-11-24
---

# Quality and security practice for similar video discovery

These are the habits I keep up while the feature is being maintained — not tied to any one stage.

- **Keys.** I never paste a key into an AI tool or a commit. It only goes in the request header, and test strings that look like keys are built at runtime. See [[resources/youtube-api-key-handling]].
- **Untrusted text.** Every video goes through `MetadataSanitizer`, and titles and channel names are only ever shown as plain text. See [[resources/untrusted-video-metadata]].
- **Quota.** Check the full cost before any call, and charge every retry. See [[resources/youtube-quota-costs]].
- **Regression tests.** Every real bug gets a test, and fixing one means searching for copies of the same logic. See [[projects/similar-video-discovery/stage-3-defect-log]].
- **History.** Once something's pushed, add to it rather than rewriting it — `.gitleaksignore` refers to commits by hash.
- **Review.** A person reviews every AI-written change through the PR.

Part of [[projects/similar-video-discovery/feature-overview]].
