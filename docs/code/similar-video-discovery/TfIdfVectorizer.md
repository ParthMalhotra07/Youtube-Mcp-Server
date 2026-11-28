# TfIdfVectorizer

Source: [`TfIdfVectorizer.java`](../../../src/main/java/com/YoutubeMcp/YoutubeMcp/similarvideo/TfIdfVectorizer.java)  
Kind: class

## What it does

TF-IDF weighting, fitted on the source video plus its candidates.

A word's weight in a video is its (boosted) count in that video times the word's inverse document frequency, so words found in every video count little and rare words count more. IDF is smoothed: `idf(t) = ln((1 + N) / (1 + df(t))) + 1`, which is never zero and never divides by zero.

With a single video (N = 1) every word has IDF 1, so the weights are plain counts: a corpus of one cannot tell common words from rare ones. A word the corpus has never seen is treated as having document frequency 0, which gives it the highest IDF.

## Members

- `public static TfIdfVectorizer fit(Collection<Map<String, Double>> corpus)`: Learns the IDF of every word from the weighted term counts of all videos in the corpus.
- `public Map<String, Double> vectorize(Map<String, Double> termWeights)`: The sparse TF-IDF vector of one video: only words that occur in it have an entry.
