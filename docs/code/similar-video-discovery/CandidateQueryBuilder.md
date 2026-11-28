# CandidateQueryBuilder

Source: [`CandidateQueryBuilder.java`](../../../src/main/java/com/YoutubeMcp/YoutubeMcp/similarvideo/CandidateQueryBuilder.java)  
Kind: class

## What it does

Builds the search text used to find candidate videos. YouTube has no related-videos endpoint, so candidates come from a search on the source video's most important terms: the top `MAX_QUERY_TERMS` TF-IDF terms of its title and tags. A missing title or tags simply contribute nothing.

Terms are weighted with `DocumentTerms` (a title word counts 3, a tag word 2) and passed through `TfIdfVectorizer`, the same pipeline the scorer uses. Only the source video is known when the query is built, so the IDF is the same for every term and the ranking comes from the field weights and repetition: a word in both the title and the tags ranks above a word in the title only, which ranks above a word in one tag. Ties keep their order of first appearance, title first.

Words come from `TextNormalizer`, so search and scoring agree on what a word is (Unicode normalisation, links removed, joiners kept inside Hindi and Persian words). A few extra words that say nothing about a video's topic are also skipped.

## Members

- `private static final Set<String> QUERY_STOP_WORDS`: Common in titles but useless for finding similar videos; English filler words are already removed.

## Implementation notes

- Only the source video is known when the query is built, so every term has the same IDF and the order comes from the field weights (title 3, tag 2) and repetition. Ties keep their first-appearance order.
