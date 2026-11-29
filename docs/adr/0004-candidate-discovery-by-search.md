# ADR 0004 — Find candidates with one text search

**Status:** Implemented on the similar-video discovery branch.

FR-03 needs videos that might be similar to the source. The YouTube Data API offers no related-videos endpoint, and a search costs about 100 quota units against 1 unit for fetching metadata.

Build one search query from the top eight TF-IDF terms of the source video's title and tags (a title word counts 3, a tag word 2, a word in both counts 5), run a single `search.list` for video IDs, and fetch their metadata in one `videos.list` batch of up to 50. The search text uses the same tokenizer and TF-IDF code as scoring, so both agree on what a word is. Only the source is known when the query is built, so the IDF is the same for every term and the order comes from the field weights and repetition; the description is left out because it adds noise. Search text and IDs come from untrusted metadata and are strictly URL-encoded.

A whole request costs about 102 units, so the service checks the budget before any call (NFR-P04). Candidates are only as good as the source's title and tags, so relevant videos can be missed; this is why results are labelled as metadata-based similarity (BR-04). Searching by channel or category alone was too broad, and several searches per request would cost too much quota.

Evidence: [CandidateServiceTest](../../src/test/java/com/YoutubeMcp/YoutubeMcp/similarvideo/CandidateServiceTest.java), [CandidateQueryBuilderTest](../../src/test/java/com/YoutubeMcp/YoutubeMcp/similarvideo/CandidateQueryBuilderTest.java), [YouTubeApiProviderSearchTest](../../src/test/java/com/YoutubeMcp/YoutubeMcp/similarvideo/YouTubeApiProviderSearchTest.java). Distilled brain notes: [search.list](../../brain/resources/youtube-search-list.md), [Quota costs](../../brain/resources/youtube-quota-costs.md).
