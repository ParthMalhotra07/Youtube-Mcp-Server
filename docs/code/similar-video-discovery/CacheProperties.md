# CacheProperties

Source: [`CacheProperties.java`](../../../src/main/java/com/YoutubeMcp/YoutubeMcp/similarvideo/CacheProperties.java)  
Kind: record

## What it does

How long YouTube answers are kept (`youtube.cache.*`). Invalid values stop startup.

## Fields

- `ttl`: how long video metadata and search results are kept: more than zero and at most {
- `unavailableTtl`: how long a video YouTube reported as unavailable is remembered, so asking again costs nothing; more than zero and no longer than {
