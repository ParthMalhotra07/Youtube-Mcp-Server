# DocumentTerms

Source: [`DocumentTerms.java`](../../../src/main/java/com/YoutubeMcp/YoutubeMcp/similarvideo/DocumentTerms.java)  
Kind: class

## What it does

Counts the words of a video's metadata, giving more weight to the fields that describe the video best: a title word counts 3, a tag word 2 and a description word 1. Missing fields contribute nothing.

## Members

- `public static Map<String, Double> weightedTerms(VideoMetadata video)`: Weighted word counts for one video.
- `public static Map<String, Double> titleAndTagTerms(VideoMetadata video)`: Weighted word counts of the title and tags only, in order of first appearance (title words first).
