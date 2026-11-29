---
title: TF-IDF and cosine similarity for video text
requirements: [FR-03]
type: research
author: PARTH-SUTARIA
date: 2026-11-25
---

# TF-IDF and cosine similarity for video text

I wanted a way to compare two videos' text that runs on our server, needs no model or training data, and that I could explain to someone in a review. TF-IDF with cosine similarity ticked all of those.

**How it works, in short.** Each word gets a weight: how often it appears in this video, times how rare it is across all the videos being compared. So "carbonara" ends up mattering a lot more than "video". I used the smoothed IDF, `ln((1 + N) / (1 + df)) + 1`, which keeps a small positive weight even for a word that's everywhere. Cosine then compares the *direction* of two word vectors rather than their length, so a video with a huge description doesn't win just for being long. Title words count 3 times, tag words twice, description words once.

**Checking it by hand.** I didn't trust the code until I'd worked an example on paper. Three tiny "videos": A = {pasta, recipe}, B = {pasta, dinner}, C = {guitar, lesson}. That gives idf(pasta) = 1.287682, 1.693147 for the others, and cos(A, B) = 0.366447. The code returned 0.366446816 and a separate Python calculation agreed. A and C share nothing, so their cosine is 0, as expected.

**What I passed on.** Embeddings would understand meaning better, but they need a model or an external service. Plain word overlap was the other option, but common words drown everything else.

**Limits I know about.** Chinese and Japanese aren't split into words, so only identical phrases match there. And when only the source video is known — as when I build the search query — every word has the same IDF, so the order really comes from the title/tag weights.

Sources: [scikit-learn TF-IDF documentation](https://scikit-learn.org/stable/modules/feature_extraction.html#tfidf-term-weighting), [cosine similarity](https://en.wikipedia.org/wiki/Cosine_similarity). Used in [[projects/similar-video-discovery/stage-2-design]].
