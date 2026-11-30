# CandidateResult

Source: [`CandidateResult.java`](../../../src/main/java/com/YoutubeMcp/YoutubeMcp/similarvideo/CandidateResult.java)  
Kind: record

## What it does

Candidates found for a source video, plus what was left out and why, so an empty or reduced result is explained rather than silent.

## Fields

- `candidates`: videos to score, without the source video or duplicates
- `unavailableCount`: candidates found by the search but gone by the time they were fetched
- `notices`: human-readable explanations, empty when there is nothing to report
