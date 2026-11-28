# QuotaTrackingProvider

Source: [`QuotaTrackingProvider.java`](../../../src/main/java/com/YoutubeMcp/YoutubeMcp/similarvideo/QuotaTrackingProvider.java)  
Kind: class  
Requirements: NFR-P04

## What it does

Charges the quota budget before every API call and rejects the call if the budget cannot cover it. Retries or caching decorators placed around this one are counted correctly, because every call that reaches the API passes through here (NFR-P04).
