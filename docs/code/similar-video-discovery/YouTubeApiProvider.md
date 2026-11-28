# YouTubeApiProvider

Source: [`YouTubeApiProvider.java`](../../../src/main/java/com/YoutubeMcp/YoutubeMcp/similarvideo/YouTubeApiProvider.java)  
Kind: class

## What it does

`YouTubeProvider` backed by the YouTube Data API (`videos.list` and `search.list`).

## Members

- `private static final Set<String> ENCODED_PARAMS`: Parameters that carry outside text (search text, ids) and so are always strictly encoded.
- `private JsonNode get(String path, Map<String, String> params)`: Calls the API and maps every failure to a `YouTubeApiException`.
- `private static YouTubeApiException classify(RestClientResponseException e)`: Maps an HTTP failure to an error code using the status and the error reason Google reports.
- `private static String text(JsonNode node, String field)`: Missing or non-text fields are unknown (null), never an invented value.

## Implementation notes

- HTTP 401, or an error reason that means the credentials were rejected, maps to `AUTHENTICATION_FAILED`. This covers expired or missing credentials, including an OAuth token if one is ever used (NFR-SEC07).
- When an error body is not JSON, its reasons cannot be read; the error is then classified from the HTTP status code alone.
