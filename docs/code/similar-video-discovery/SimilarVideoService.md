# SimilarVideoService

Source: [`SimilarVideoService.java`](../../../src/main/java/com/YoutubeMcp/YoutubeMcp/similarvideo/SimilarVideoService.java)  
Kind: class  
Requirements: BR-04, FR-01, FR-05, NFR-P02, NFR-Q06

## What it does

Finds videos similar to a given one (FR-01 to FR-05): parse the URL or ID, check the quota for the whole request, fetch the source video, find candidates, score them, rank them, and build the result. Each step is done by the class that owns it; this class only connects them.

`tryFindSimilar` is the safe entry point: it validates the input, limits the response time (NFR-P02) and turns every failure into a `ServiceResult.Failure` with an error code and a readable message, so nothing is thrown to the caller.

## Members

- `static final String DISCLAIMER`: BR-04: say plainly what the results are and are not.
- `static final String DURATION_UNAVAILABLE`: Shown instead of a length when YouTube did not report one; never shown as 0 (NFR-Q06).
- `static final Duration RESPONSE_TIME_LIMIT`: NFR-P02: a request must answer within 15 seconds.
- `public ServiceResult<SimilarVideoResult> tryFindSimilar(String videoUrlOrId, Integer maxResults)`: Safe entry point for the tool: never throws.
- `private static ServiceResult<SimilarVideoResult> fromFailure(Throwable failure)`: Maps a failure to its error code.
- `private static Throwable knownCause(Throwable failure)`: The first known failure in the cause chain (up to five levels), or the failure itself.
- `public SimilarVideoResult findSimilar(String videoUrlOrId, int maxResults)`: The request itself.

## Implementation notes

- The quota for the whole request (source video, one search, one batch: about 102 units) is checked before any YouTube call is made, so a request either has the budget to finish or makes no call at all.
