# ScoringWeights

Source: [`ScoringWeights.java`](../../../src/main/java/com/YoutubeMcp/YoutubeMcp/similarvideo/ScoringWeights.java)  
Kind: record

## What it does

How much each similarity signal counts in the final score. The defaults follow the feature specification: 0.6 text, 0.15 category, 0.1 channel, 0.1 duration and 0.05 recency. Tag overlap stays available as a separate signal but is weighted 0 by default, because tags already feed the text signal. The choice is recorded in ADR 0005.

Every weight must be a finite number from 0 to 1, and together they must sum to 1 (within `SUM_TOLERANCE`), so a perfect match always scores 1 and no signal can dominate by accident or be made negative.

## Fields

- `text`: TF-IDF cosine of title, tags and description
- `tags`: overlap of the two tag sets
- `category`: both videos in the same YouTube category
- `channel`: both videos from the same channel
- `duration`: how close the two lengths are
- `recency`: how recently the candidate was published
