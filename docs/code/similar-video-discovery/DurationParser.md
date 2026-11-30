# DurationParser

Source: [`DurationParser.java`](../../../src/main/java/com/YoutubeMcp/YoutubeMcp/similarvideo/DurationParser.java)  
Kind: class  
Requirements: BR-05

## What it does

Parses the ISO-8601 durations returned by the YouTube API, e.g. `PT1H2M3S`.

An unknown or unparsable duration is reported as empty, never as zero, so it is not mistaken for a real 0-second video (BR-05).
