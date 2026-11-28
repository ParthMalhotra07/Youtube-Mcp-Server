package com.YoutubeMcp.YoutubeMcp.similarvideo;

import static org.springframework.test.web.client.ExpectedCount.manyTimes;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.anything;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.http.client.MockClientHttpResponse;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * A fake YouTube Data API for integration and system tests (TQ-5): it answers {@code videos.list}
 * and {@code search.list} like the real API, from the synthetic fixtures, for any number of
 * requests. Requests go through the real HTTP client and the real provider, so parsing, cleaning,
 * caching, retry and quota all run as in production; only the network is replaced.
 *
 * <p>Catalogue: the videos in {@code videos_ok} and {@code videos_batch}. An id outside it is
 * answered like a private or deleted video (left out of the result). Every search returns the ids
 * of {@code search_ok}.
 */
public final class FixtureYouTubeServer {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final RestClient.Builder builder;
    private final Map<String, JsonNode> catalogue = new LinkedHashMap<>();
    private final JsonNode searchResult;
    private final AtomicInteger requests = new AtomicInteger();

    public FixtureYouTubeServer() {
        this(RestClient.builder().baseUrl(YouTubeApiProvider.BASE_URL));
    }

    /** Uses the given builder, for example one that already carries the credentials interceptor. */
    public FixtureYouTubeServer(RestClient.Builder builder) {
        this.builder = builder;
        for (String name : List.of("videos_ok", "videos_batch")) {
            for (JsonNode item : read(name).get("items")) {
                catalogue.put(item.get("id").asString(), item);
            }
        }
        this.searchResult = read("search_ok");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(manyTimes(), anything()).andRespond(request -> answer(request.getURI()));
    }

    /** The client to give to {@link YouTubeApiProvider}. */
    public RestClient client() {
        return builder.build();
    }

    /** How many HTTP requests reached the fake API. */
    public int requestCount() {
        return requests.get();
    }

    private MockClientHttpResponse answer(URI uri) {
        requests.incrementAndGet();
        String path = uri.getPath();
        JsonNode body;
        if (path.endsWith("/search")) {
            body = searchResult;
        } else if (path.endsWith("/videos")) {
            body = videos(UriComponentsBuilder.fromUri(uri).build(true).getQueryParams().getFirst("id"));
        } else {
            return new MockClientHttpResponse(new byte[0], HttpStatus.NOT_FOUND);
        }
        MockClientHttpResponse response = new MockClientHttpResponse(
                JSON.writeValueAsBytes(body), HttpStatus.OK);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        return response;
    }

    private JsonNode videos(String encodedIds) {
        ObjectNode body = JSON.createObjectNode();
        ArrayNode items = body.putArray("items");
        if (encodedIds != null) {
            for (String id : java.net.URLDecoder.decode(encodedIds, StandardCharsets.UTF_8).split(",")) {
                JsonNode item = catalogue.get(id);
                if (item != null) {
                    items.add(item);
                }
            }
        }
        return body;
    }

    private static JsonNode read(String fixture) {
        try {
            return JSON.readTree(new ClassPathResource("fixtures/" + fixture + ".json")
                    .getContentAsString(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
