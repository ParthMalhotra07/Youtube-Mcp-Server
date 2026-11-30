# LogRedaction

Source: [`LogRedaction.java`](../../../src/main/java/com/YoutubeMcp/YoutubeMcp/similarvideo/LogRedaction.java)  
Kind: class  
Requirements: NFR-SEC02

## What it does

Removes secrets from text before it is logged (NFR-SEC02). Used for anything that comes from outside this code, such as exception messages from libraries, which could contain a URL, a header or a response body.

It removes the configured API key wherever it appears, anything shaped like a Google API key, `key=` and `access_token=` URL parameters, bearer tokens, and `x-goog-api-key` values. Exceptions are logged with `describe`, not as raw stack traces, because a raw trace prints every message unredacted.

## Members

- `static final int MIN_SECRET_LENGTH`: Shorter strings are not registered: redacting them everywhere would mangle normal log text.
- `static void registerSecret(String secret)`: Remembers a secret (for example the configured API key) so it is removed wherever it appears.
- `public static String describe(Throwable failure)`: A one-line description of a failure for the log: each exception's class and redacted message, following up to five causes, plus where the first one was thrown.
