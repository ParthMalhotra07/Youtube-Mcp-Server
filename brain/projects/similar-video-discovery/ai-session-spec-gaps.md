---
title: AI session for closing the similar video specification gaps
requirements: [FR-03, FR-04, FR-05, BR-05, TQ-8]
type: ai-session
author: PARTH-SUTARIA
date: 2026-11-29
---

# AI session for closing the similar video specification gaps

**Goal.** Hold the finished feature up against the original spec and close every gap.

**How I prompted, and why.** I pasted the original spec and asked "check is all this done??" — I wanted it compared against what was actually asked for, not against my own plan, which could have drifted. Then I said "do not do new commits, just change code", because I wanted each fix to live in the commit it belonged to. When it asked whether that meant rewriting history, I said yes, knowing it would need a force-push. Afterwards I asked it to push, and when CI broke I chose "one new commit" for the fix, since a normal commit felt safer than another force-push.

**What worked.** The comparison found six real gaps — no `status` field, no recency signal, weights that didn't match the spec, a search query that wasn't TF-IDF based, no fake provider with an integration test, and inline comments in the code. All six are fixed; 712 tests pass and Checkstyle, the secret scan and the validators are clean. Each fix went into its original commit with the message, date and author unchanged, and my teammates' merged commits kept their hashes.

**What went wrong.** The secret scan in CI failed twice. `.gitleaksignore` refers to commits by hash, so the rewrite broke it — and a teammate's branch still has the old commit, so I needed both the old and new hashes. Five older commits also stopped compiling on their own, because a test added on day 7 still uses the old constructor. A second force-push to fix that was blocked, so I've left it.

**What I kept and what I changed.** I kept the recency design: measured against today, halving every year, with a clock I can fix in tests. I asked for an honest note that "TF-IDF" over a single video really boils down to weighted word counts. And I went for two small normal commits to fix CI rather than rewriting history again.

**Outcome.** PR #7 is at `af97f61` with CI passing. See [[projects/similar-video-discovery/stage-2-design]], [[projects/similar-video-discovery/stage-4-review]] and [[resources/similar-video-output-for-playlists]].
