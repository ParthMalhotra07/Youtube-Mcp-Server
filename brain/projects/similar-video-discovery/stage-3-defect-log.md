---
title: Defect log for similar video discovery
requirements: [FR-03, FR-05, BR-05, TQ-8]
type: project
author: PARTH-SUTARIA
date: 2026-11-28
---

# Defect log for similar video discovery

Stage 3, Testing and CI. These are the real bugs I found, each with the test that now guards it (TQ-8). Mistakes in my test code are in [[projects/similar-video-discovery/stage-3-build-and-tests]] instead. [PR #7](https://github.com/ParthMalhotra07/Youtube-Mcp-Server/pull/7).

1. **A Hindi title produced an empty search query.** My word splitter cut words at vowel signs, which are "combining marks" in Unicode, so every word fell apart into single letters and got dropped. Fix: keep `\p{M}` inside words. Guarded by `CandidateQueryBuilderTest.keepsHindiWordsWholeIncludingVowelSigns`, plus Thai and Chinese cases.
2. **Cosine similarity would crash on any word only one video had.** It unboxed a `null` from the other vector. I spotted this reading the code before any test caught it. Fix: only add to the dot product when both videos have the word. Test: `CosineSimilarityTest.worksWhenAWordIsInOnlyOneOfTheVectors`.
3. **Hindi and Persian words were split at zero-width joiners.** The tokenizer treated U+200C and U+200D as separators — even though the sanitizer deliberately keeps them. Fix: keep them inside words. Tests: `TextNormalizerTest.keepsConjunctsThatContainAZeroWidthJoiner` and the Persian case.
4. **Two videos with no tags scored NaN, and a missing category counted as a mismatch.** That's 0/0 overlap and "unknown" being treated as 0. Fix: leave unknown signals out and rescale the rest (BR-05). Tests: `SimilarityScorerTest.TagSignal.isUnknownNotNaNWhenEitherVideoHasNoTags` and `anUnknownSignalScoresBetweenAMatchAndAMismatch`.
5. **Redacting a key in a log line also ate the next `}`.** The pattern didn't stop at brackets. Fix: stop at `}`, `]` and `)`. Test: `LogRedactionTest.secretsInUrlsAndHeadersAreRemoved`.
6. **The query builder had bugs 1 and 3 all over again**, kept links as search words and ignored full-width letters. It had its own copy of the tokenizer that never got the earlier fixes. Fix: it now uses `TextNormalizer`, the same as scoring. Tests: the Persian, link and full-width cases in `CandidateQueryBuilderTest`.
7. **Key-shaped strings in tests set off the CI secret scan.** They were literal strings in the source. Fix: build them at runtime. Guarded by the CI Gitleaks step.
8. **A cross-feature test failed with "Unknown tool".** It assumed every teammate's tool would be there. Fix: only call the tools the server actually lists.

The lesson I took from number 6: when I fix a bug, I now search for other copies of the same logic straight away. That one lived for five days because I didn't.

Related: [[resources/untrusted-video-metadata]], [[resources/tf-idf-and-cosine-similarity]], [[projects/similar-video-discovery/stage-3-review]].
