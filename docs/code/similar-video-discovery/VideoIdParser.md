# VideoIdParser

Source: [`VideoIdParser.java`](../../../src/main/java/com/YoutubeMcp/YoutubeMcp/similarvideo/VideoIdParser.java)  
Kind: class  
Requirements: FR-01

## What it does

Extracts and validates the 11-character YouTube video ID from a URL or a bare ID (FR-01).

Supported forms: `watch?v=`, `youtu.be/`, `/shorts/`, `/embed/`, `/live/`, `m.` and `music.` hosts, or a bare ID. Input is untrusted: only an allowlisted host over http(s) is accepted and the result must match `[A-Za-z0-9_-]{11`} exactly.

## Members

- `static boolean isVideoId(String candidate)`: True if the text is exactly a well-formed video ID (11 characters: letters, digits, '-' or '_').
