# CosineSimilarity

Source: [`CosineSimilarity.java`](../../../src/main/java/com/YoutubeMcp/YoutubeMcp/similarvideo/CosineSimilarity.java)  
Kind: class

## What it does

Cosine similarity between two sparse vectors: 1 means the same direction (same words in the same proportions), 0 means no word in common.

A video with no usable words has no direction, so its similarity to anything is 0.0: "unknown" is never reported as a match, and the result is never NaN.

## Implementation notes

- The loop walks the smaller of the two vectors and looks each word up in the larger one. Only words that both videos contain add to the dot product, so the cost depends on the shorter vector.
- Floating-point rounding can push a perfect match slightly above 1, so the result is clamped to the range 0 to 1 before it is returned.
