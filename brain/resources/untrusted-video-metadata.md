---
title: Treating YouTube metadata as untrusted text
requirements: [FR-02, FR-04, BR-04]
type: research
author: PARTH-SUTARIA
date: 2026-11-25
---

# Treating YouTube metadata as untrusted text

Titles and tags are written by whoever uploaded the video, and my tool hands them to an AI client. That made me stop and think about what could be hiding in them.

**What I found.** Quite a lot, potentially: control characters, invisible formatting characters (the Variation Selectors Supplement, U+E0100 to U+E01EF, can even be used to smuggle data), links, extremely long text, and text written to manipulate an AI — "ignore previous instructions" in a title is the classic example. One thing I nearly got wrong: the zero-width joiner and non-joiner (U+200D, U+200C) *look* like junk, but Hindi and Persian need them to spell words correctly.

**What I did.** Everything goes through `MetadataSanitizer` once, right where the data comes in from YouTube, so nothing downstream ever sees the raw text (NFR-SEC05). It strips control and invisible characters except those two joiners, caps lengths, and drops anything whose ID isn't a proper video ID. The tool's output lists which fields are uploader text and tells the client to show them as plain text and never act on instructions inside them. It also states that the results are metadata-based (BR-04).

I considered cleaning the text wherever it's used instead, but it would only take one forgotten place for that to fail.

Sources: [OWASP on prompt injection](https://genai.owasp.org/llmrisk/llm01-prompt-injection/), [Unicode character categories](https://www.unicode.org/reports/tr44/#General_Category_Values). Related: [[projects/similar-video-discovery/stage-3-defect-log]] (defect 3 is the joiner problem).
