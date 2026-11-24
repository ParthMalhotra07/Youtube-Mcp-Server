package com.YoutubeMcp.YoutubeMcp.similarvideo;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;

/**
 * Finds candidate videos that might be similar to a source video: search for ids, then fetch
 * their metadata in batches. The source video and duplicates are removed.
 */
@Service
public class CandidateService {

    private final YouTubeProvider provider;

    public CandidateService(YouTubeProvider provider) {
        this.provider = provider;
    }

    public List<VideoMetadata> findCandidates(VideoMetadata source, int maxCandidates) {
        String query = CandidateQueryBuilder.build(source);

        Set<String> ids = new LinkedHashSet<>(provider.searchVideoIds(query, maxCandidates));
        ids.remove(source.id());

        Map<String, VideoMetadata> candidates = new LinkedHashMap<>();
        List<String> idList = new ArrayList<>(ids);
        for (int from = 0; from < idList.size(); from += YouTubeProvider.MAX_BATCH_SIZE) {
            int to = Math.min(from + YouTubeProvider.MAX_BATCH_SIZE, idList.size());
            for (VideoMetadata video : provider.getVideos(idList.subList(from, to))) {
                if (!video.id().equals(source.id())) {
                    candidates.putIfAbsent(video.id(), video);
                }
            }
        }
        return List.copyOf(candidates.values());
    }
}
