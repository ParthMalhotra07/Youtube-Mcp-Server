# YouTubeProvider

Source: [`YouTubeProvider.java`](../../../src/main/java/com/YoutubeMcp/YoutubeMcp/similarvideo/YouTubeProvider.java)  
Kind: interface  
Requirements: NFR-Q03

## What it does

Boundary between similar-video discovery and the YouTube Data API (NFR-Q03), so the rest of the feature can be tested with a fake provider and no network.

## Members

- `VideoMetadata getVideo(String videoId)`: Fetches one video (1 quota unit).
- `List<String> searchVideoIds(String query, int maxResults)`: Searches for videos matching the text and returns their ids (100 quota units).
- `List<VideoMetadata> getVideos(List<String> videoIds)`: Fetches several videos in one call (1 quota unit, at most `MAX_BATCH_SIZE` ids).
