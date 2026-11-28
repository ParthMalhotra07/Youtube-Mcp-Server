# Ranker

Source: [`Ranker.java`](../../../src/main/java/com/YoutubeMcp/YoutubeMcp/similarvideo/Ranker.java)  
Kind: class

## What it does

Orders scored candidates from most to least similar and keeps the top ones. Ties are broken by newest first, then by video id, so the same input always gives the same order.

Candidates below the minimum score are dropped: a list of "similar" videos should not be padded with ones that share nothing meaningful. A score that is not a finite number is never ranked (NaN would otherwise sort to the top).

## Members

- `public static final int MAX_RESULTS`: Most results one request can return (SRS: maxResults 1 to 50).
- `public static final int DEFAULT_RESULTS`: Results returned when the caller does not say how many.
- `public static List<ScoredVideo> rank(List<ScoredVideo> scored, int limit)`: Ranks without a minimum score.
- `public static List<ScoredVideo> rank(List<ScoredVideo> scored, int limit, double minimumScore)`
