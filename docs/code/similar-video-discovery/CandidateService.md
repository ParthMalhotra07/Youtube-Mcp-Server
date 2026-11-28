# CandidateService

Source: [`CandidateService.java`](../../../src/main/java/com/YoutubeMcp/YoutubeMcp/similarvideo/CandidateService.java)  
Kind: class

## What it does

Finds candidate videos that might be similar to a source video: search for ids, then fetch their metadata in batches. The source video and duplicates are removed. The quota the work needs is checked before any call is made, and the number of candidates is capped.

## Members

- `public static final int MAX_CANDIDATES`: Upper limit on candidates per request: one search page, which keeps cost and scoring time bounded.
- `public CandidateResult findCandidates(VideoMetadata source, int maxCandidates)`
