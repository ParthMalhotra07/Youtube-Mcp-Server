# ApiKeyCredentials

Source: [`ApiKeyCredentials.java`](../../../src/main/java/com/YoutubeMcp/YoutubeMcp/similarvideo/ApiKeyCredentials.java)  
Kind: class

## What it does

API-key authentication. The key is sent in the `x-goog-api-key` header, never in the URL, so it cannot leak through logged URLs or exception messages (SRS 3.4). It is never printed: `toString()` is redacted.
