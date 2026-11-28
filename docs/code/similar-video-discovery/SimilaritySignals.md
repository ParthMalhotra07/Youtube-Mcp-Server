# SimilaritySignals

Source: [`SimilaritySignals.java`](../../../src/main/java/com/YoutubeMcp/YoutubeMcp/similarvideo/SimilaritySignals.java)  
Kind: record  
Requirements: BR-05

## What it does

The individual similarity signals between a source video and one candidate, each between 0 and 1, kept next to the final score so a result can be explained.

A `null` signal means *unknown*: at least one of the two videos lacks the data (no tags, no category, unknown length, unknown publish date). Unknown is neither a match nor a mismatch (BR-05), so it is left out of the score instead of counting as 0.

## Fields

- `text`: TF-IDF cosine of title, tags and description; always known (0 when nothing to compare)
- `tags`: Jaccard overlap of the tag sets, or null if either video has no tags
- `category`: 1 if both videos are in the same category, 0 if not, null if either is unknown
- `channel`: 1 if both videos are from the same channel, 0 if not, null if either is unknown
- `duration`: shorter length / longer length, or null if either length is unknown or zero
- `recency`: 1 for a candidate published now, halving every year of age, or null if its publish date is unknown
