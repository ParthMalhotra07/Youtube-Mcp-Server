# ADR 0004 — Find candidates with one text search

**Status:** Implemented on the similar-video discovery branch.

FR-03 needs videos that might be similar to the source. The YouTube Data API offers no related-videos endpoint, and a search costs about 100 quota units against 1 unit for fetching metadata.

Build one search query from up to four title words and up to five tags of the source video, run a single `search.list` for video IDs, and fetch their metadata in one `videos.list` batch of up to 50. The search text uses the same tokenizer as scoring, so both agree on what a word is. Search text and IDs come from untrusted metadata and are strictly URL-encoded.

A whole request costs about 102 units, so the service checks the budget before any call (NFR-P04). Candidates are only as good as the source's title and tags, so relevant videos can be missed; this is why results are labelled as metadata-based similarity (BR-04). Searching by channel or category alone was too broad, and several searches per request would cost too much quota.

Evidence: [CandidateServiceTest](../../src/test/java/com/YoutubeMcp/YoutubeMcp/similarvideo/CandidateServiceTest.java), [CandidateQueryBuilderTest](../../src/test/java/com/YoutubeMcp/YoutubeMcp/similarvideo/CandidateQueryBuilderTest.java), [YouTubeApiProviderSearchTest](../../src/test/java/com/YoutubeMcp/YoutubeMcp/similarvideo/YouTubeApiProviderSearchTest.java). Research notes are kept in the owner's local vault (`adr-002-candidate-discovery-draft`, `youtube-quota-costs`).
