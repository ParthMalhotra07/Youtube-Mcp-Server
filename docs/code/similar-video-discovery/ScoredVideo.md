# ScoredVideo

Source: [`ScoredVideo.java`](../../../src/main/java/com/YoutubeMcp/YoutubeMcp/similarvideo/ScoredVideo.java)  
Kind: record

## What it does

A candidate video with its overall similarity to the source and the signals behind it.

## Fields

- `video`: the candidate
- `score`: weighted combination of the known signals, renormalised over their weights, between 0 and 1
- `signals`: the individual signals the score was built from (null = unknown, left out)
- `coverage`: share of the total weight that came from known signals, between 0 and 1: a score with coverage 0.60 rests on the text alone, one with coverage 1.0 on every signal
