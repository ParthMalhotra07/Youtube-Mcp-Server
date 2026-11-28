# SimilarityProperties

Source: [`SimilarityProperties.java`](../../../src/main/java/com/YoutubeMcp/YoutubeMcp/similarvideo/SimilarityProperties.java)  
Kind: record  
Requirements: TBD-5

## What it does

Similarity settings from configuration (`youtube.similarity.*`). Any weight left out uses the default from `ScoringWeights.DEFAULT`. Invalid values stop the application at startup with a clear message instead of producing odd rankings later.

## Fields

- `minimumScore`: candidates scoring below this are not returned (SRS TBD-5); default {
