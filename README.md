# YouTube MCP Server

An MCP server that helps people explore YouTube through the official YouTube Data API.

## Similar video discovery (feature 4.1)

The `find_similar_videos` tool takes a YouTube URL or video ID and returns a ranked list of videos that are similar by their public metadata (title, tags, description, category, channel and length). It is metadata-based similarity, not YouTube's own related videos, which the API does not offer.

Run it locally:

1. Create a YouTube Data API v3 key in Google Cloud and restrict it to that API.
2. Set it in your environment, never in a file that is committed: `YOUTUBE_API_KEY=...` (see `.env.example`).
3. Start the server: `./mvnw spring-boot:run`.
4. Run the tests, which need no real key: `YOUTUBE_API_KEY=test ./mvnw verify`.

Each call uses about 102 units of the daily YouTube quota; repeated calls are cached. Details: [tool contract, errors, quota and settings](docs/similar-video-discovery.md), [similar channels, MCP resources, and unified quota](docs/similar-channels-and-resources.md), [traceability](docs/traceability/similar-video-discovery.md), [test evidence](docs/testing/similar-video-discovery.md).

## Full execution (all features, after the feature branches are merged)

Connect your MCP client to the YouTube server at `http://127.0.0.1:8081/mcp` over Streamable HTTP, using the bearer token generated for that server run.

1. Set `YOUTUBE_API_KEY` in your environment first: the similar-video tool needs it and the server does not start without it. The team's launcher does not set it.
2. Create a Google OAuth web client for the account-based features (recommendations, engagement, playlists).
3. Run `scripts/start-youtube.ps1` (Windows). It asks for the OAuth client ID and secret, prints the MCP bearer token, and starts the server with the `youtube` profile on port 8081.
4. Add the server to your MCP client with that bearer token, then sign in with Google in the browser when an account-based tool asks for it. `find_similar_videos` works without signing in.
5. Check everything locally with `bash scripts/local-check.sh` (build, tests, server start, health check). The end-to-end test `AllFeaturesSystemTest` calls every feature through MCP with fixtures, no network.
