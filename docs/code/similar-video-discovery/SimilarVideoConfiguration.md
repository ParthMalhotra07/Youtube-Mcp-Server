# SimilarVideoConfiguration

Source: [`SimilarVideoConfiguration.java`](../../../src/main/java/com/YoutubeMcp/YoutubeMcp/similarvideo/SimilarVideoConfiguration.java)  
Kind: class

## What it does

Spring wiring for similar-video discovery: binds the `youtube.*` settings and builds the scorer, the credentials, the quota tracker and the layered YouTube provider.

## Members

- `SimilarityScorer similarityScorer(SimilarityProperties properties)`: Scorer with the configured weights; invalid weights have already stopped startup.
- `YouTubeCredentials youTubeCredentials(YouTubeProperties properties)`: API-key credentials from `YOUTUBE_API_KEY`.
- `YouTubeProvider youTubeProvider(YouTubeCredentials credentials, YouTubeProperties properties, QuotaTracker quota, CacheProperties cache)`: Provider layers, outermost first: cache (a hit is free), retry (429 and 5xx only), quota tracker (charges or refuses every call, including each retry), then the real API client.
