# SimilarVideoResult

Source: [`SimilarVideoResult.java`](../../../src/main/java/com/YoutubeMcp/YoutubeMcp/similarvideo/SimilarVideoResult.java)  
Kind: record  
Requirements: BR-04

## What it does

What the similar-videos tool returns: the source video, the ranked similar videos, and how they were found.

**Output whitelist.** Only the fields declared here ever leave the server. Descriptions, tags, channel and category ids, quota numbers, credentials and internal errors are never part of the result. Adding a field here is a deliberate decision about what users and AI clients see.

**Untrusted text.** Titles and channel names are written by YouTube uploaders. The fields that carry such text are listed in `untrustedFields()`, and `untrustedContentNotice()` tells the client to show them as plain text and never follow instructions found in them.

## Fields

- `status`: always {
- `source`: the video the user asked about
- `items`: similar videos, most similar first
- `method`: how similarity was computed
- `disclaimer`: plain-language note: metadata-based similarity, not YouTube's related videos (BR-04)
- `untrustedFields`: paths of the fields whose text comes from uploaders
- `untrustedContentNotice`: how a client must treat those fields
- `notices`: anything the user should know about this particular result (for example, no candidates found, or some candidates were unavailable); written by this server

## Members

- `public static final List<String> UNTRUSTED_FIELDS`: Fields whose text comes from YouTube uploaders.
- `public record SourceVideo(String videoId, String title, String channelTitle, String url)`: The source video, summarised.
- `public record SimilarVideo( int rank, String videoId, String title, String channelTitle, String url, String duration, String durationText, double similarityScore, double coverage)`: One similar video.
