package com.YoutubeMcp.YoutubeMcp.similarvideo;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

/** {@link YouTubeProvider} backed by the YouTube Data API {@code videos.list} endpoint (1 quota unit). */
public class YouTubeApiProvider implements YouTubeProvider {

    static final String BASE_URL = "https://www.googleapis.com/youtube/v3";

    private static final String FIELDS =
            "items(id,snippet(title,description,tags,categoryId,channelId,channelTitle,publishedAt,defaultLanguage),"
                    + "contentDetails(duration))";

    private final RestClient restClient;

    public YouTubeApiProvider(RestClient restClient) {
        this.restClient = restClient;
    }

    @Override
    public VideoMetadata getVideo(String videoId) {
        JsonNode response = restClient.get()
                .uri(uri -> uri.path("/videos")
                        .queryParam("part", "snippet,contentDetails")
                        .queryParam("id", videoId)
                        .queryParam("fields", FIELDS)
                        .build())
                .retrieve()
                .body(JsonNode.class);
        return toMetadata(response.get("items").get(0));
    }

    private static VideoMetadata toMetadata(JsonNode item) {
        JsonNode snippet = item.get("snippet");
        List<String> tags = new ArrayList<>();
        for (JsonNode tag : snippet.get("tags")) {
            tags.add(tag.asString());
        }
        return new VideoMetadata(
                item.get("id").asString(),
                snippet.get("title").asString(),
                snippet.get("description").asString(),
                tags,
                snippet.get("categoryId").asString(),
                snippet.get("channelId").asString(),
                snippet.get("channelTitle").asString(),
                Instant.parse(snippet.get("publishedAt").asString()),
                DurationParser.parse(item.get("contentDetails").get("duration").asString()).orElse(null),
                snippet.get("defaultLanguage").asString());
    }
}
