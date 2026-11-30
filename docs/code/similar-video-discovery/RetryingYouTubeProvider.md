# RetryingYouTubeProvider

Source: [`RetryingYouTubeProvider.java`](../../../src/main/java/com/YoutubeMcp/YoutubeMcp/similarvideo/RetryingYouTubeProvider.java)  
Kind: class  
Requirements: NFR-P04

## What it does

Tries a call again when YouTube says it is briefly overloaded (rate limited, 429) or failing (5xx): at most `MAX_RETRIES` more times, waiting longer each time with random jitter so many clients do not retry in step.

It sits outside the quota layer, so every retry passes through the quota tracker and is charged (or refused) before it is sent (NFR-P04). Other failures, such as an unavailable video, an invalid key or a used-up quota, are not retried: trying again would not help.

## Members

- `interface Sleeper`: Waits between attempts; replaceable in tests so they do not really sleep.
- `Duration delayBefore(int retry)`: Base delay doubled for each retry, times a random factor from 0.5 to 1.5.
