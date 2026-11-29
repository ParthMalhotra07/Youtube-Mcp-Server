# YouTubeProperties

Source: [`YouTubeProperties.java`](../../../src/main/java/com/YoutubeMcp/YoutubeMcp/similarvideo/YouTubeProperties.java)  
Kind: record  
Requirements: NFR-SEC01, NFR-SEC02

## What it does

YouTube Data API settings for similar-video discovery. Feature 4.1 reads only public data, so a restricted API key is enough (NFR-SEC01). The key comes from the `YOUTUBE_API_KEY` environment variable and is never committed.

## Members

- `public String toString()`: Keeps the key out of logs and error output (NFR-SEC02).
