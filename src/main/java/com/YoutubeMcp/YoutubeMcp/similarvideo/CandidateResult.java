package com.YoutubeMcp.YoutubeMcp.similarvideo;

import java.util.List;

/**
 * Candidates found for a source video, plus what was left out and why, so an empty or reduced
 * result is explained rather than silent.
 *
 * @param candidates videos to score, without the source video or duplicates
 * @param unavailableCount candidates found by the search but gone by the time they were fetched
 * @param notices human-readable explanations, empty when there is nothing to report
 */
public record CandidateResult(List<VideoMetadata> candidates, int unavailableCount, List<String> notices) {

    public CandidateResult {
        candidates = List.copyOf(candidates);
        notices = List.copyOf(notices);
    }
}
