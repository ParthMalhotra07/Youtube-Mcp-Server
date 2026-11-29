# ADR 0005 — Score similarity as a weighted average of five metadata signals

**Status:** Implemented on the similar-video discovery branch. Weights are a starting point (SRS TBD-5).

Similarity must be computed locally from metadata, be explainable, and treat unknown data as neither a match nor a mismatch (BR-05).

Score each candidate as a weighted average of TF-IDF cosine of the text (0.55; title words count 3, tag words 2, description words 1), tag overlap (0.20), same category (0.10), same channel (0.10) and length closeness (0.05). A signal that is unknown for either video is left out and the remaining weights are renormalised; each result reports `coverage`, the share of weight that was known. Rank by score, then newest, then video ID, and drop candidates below a minimum score of 0.05.

Text dominates because it carries the most information; category and channel are weak on their own, and length only nudges. The weights are configurable and validated at startup. Scoring 100 large candidates takes well under the 2-second limit of NFR-P01. The scores are a hint, not a verdict: they have been checked against hand-computed examples and small synthetic sets, not yet against real users' judgement. Text alone, learned weights and embedding models were rejected as, respectively, ignoring strong signals, needing labelled data, and needing an external model.

Evidence: [SimilarityScorerTest](../../src/test/java/com/YoutubeMcp/YoutubeMcp/similarvideo/SimilarityScorerTest.java), [CosineSimilarityTest](../../src/test/java/com/YoutubeMcp/YoutubeMcp/similarvideo/CosineSimilarityTest.java), [ScoringPerformanceTest](../../src/test/java/com/YoutubeMcp/YoutubeMcp/similarvideo/ScoringPerformanceTest.java). Research notes are kept in the owner's local vault (`adr-003-similarity-weights-draft`, `tf-idf-and-cosine-similarity`).
