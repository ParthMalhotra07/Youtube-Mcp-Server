# ServiceResult

Source: [`ServiceResult.java`](../../../src/main/java/com/YoutubeMcp/YoutubeMcp/similarvideo/ServiceResult.java)  
Kind: interface

## What it does

The outcome of a request: either a value or a failure with an `ErrorCode` and a message a person can read (SRS 3.1). Callers handle both cases with a `switch`, so a failure can never be forgotten and nothing is thrown across the tool boundary.

## Members

- `record Failure<T>(ErrorCode code, String message) implements ServiceResult<T>`
