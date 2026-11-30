# QuotaEstimator

Source: [`QuotaEstimator.java`](../../../src/main/java/com/YoutubeMcp/YoutubeMcp/similarvideo/QuotaEstimator.java)  
Kind: class  
Requirements: NFR-P03, NFR-P04

## What it does

Estimates the quota a request will use, before any call is made (NFR-P03, NFR-P04). Costs are from the YouTube Data API quota table and still need confirming against a live call.

## Members

- `public static int estimateCandidateDiscovery(int maxCandidates)`: Search for ids, then fetch the candidates in batches.
- `public static int estimateSimilarVideoRequest(int maxCandidates)`: The whole similar-video request: fetch the source video, then discover candidates.
