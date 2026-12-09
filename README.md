# YouTube Video Intelligence MCP Server

Discover similar videos and channels, get account-based recommendations, analyse YouTube engagement, and build private playlists after approving a preview. The Java 21 and Spring Boot server uses the official YouTube Data API v3 over a local Streamable HTTP MCP connection.

| Operation | MCP entry point | Guide |
| --- | --- | --- |
| Similar videos | `find_similar_videos` | [Input, ranking and errors](docs/similar-video-discovery.md) |
| Similar channels | `find_similar_channels` | [Supported channel IDs, handles and username URLs](docs/similar-channels-and-resources.md) |
| Personalised recommendations | `personalised_video_recommendations` | [Google consent, source coverage and examples](docs/personalised-recommendations.md) |
| Engagement analysis | `analyze_youtube_engagement` | [Channels, categories, duration and date comparisons](docs/engagement-and-playlists.md) |
| Playlist curation | `propose_youtube_playlist`, `create_confirmed_youtube_playlist` | [Constraints, browser approval and recovery](docs/engagement-and-playlists.md) |
| Read-only resources | `youtube://capabilities`, `youtube://quota`, `youtube://playlist-proposals/{proposalId}` | [Access rules and local quota estimate](docs/similar-channels-and-resources.md) |

## Run locally

The MCP server is available at `http://127.0.0.1:8081/mcp` over Streamable HTTP and uses a per-run bearer token.

Run `bash scripts/local-check.sh` on macOS/Linux or `powershell -ExecutionPolicy Bypass -File .\scripts\local-check.ps1` on Windows to build, test, start the server, and fetch its health status with a synthetic API key. Use Java 21.

For live public discovery, enable YouTube Data API v3 in the team's Google Cloud project, restrict its API key to that API, and set `YOUTUBE_API_KEY` privately in your environment. Start with `bash ./mvnw spring-boot:run -Dspring-boot.run.arguments=--server.address=127.0.0.1` and connect a Streamable HTTP MCP client to `http://localhost:8080/mcp`.

For the full product demo, use the [Google OAuth setup](docs/personalised-recommendations.md#local-oauth-setup) and [playlist scope and confirmation instructions](docs/engagement-and-playlists.md). Start the `youtube` profile with the same API key and port used by the client and OAuth redirect. Use the MCP bearer token in the client and keep the Google-connected browser available for approval. [Demo steps and submission evidence](docs/submission.md) cover all five product requirements and the skills.

## Project materials

- [Current requirements and system design](docs/design/system.md)
- [Requirements and test traceability](docs/traceability/README.md)
- [CI and local verification](docs/ci-and-testing.md)
- [Second Brain](brain/index.md) and [agent skills](skills/)
- [Reference PDFs](docs/reference/README.md) and [changelog](CHANGELOG.md)
