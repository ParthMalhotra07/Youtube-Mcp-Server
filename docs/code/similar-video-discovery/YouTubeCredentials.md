# YouTubeCredentials

Source: [`YouTubeCredentials.java`](../../../src/main/java/com/YoutubeMcp/YoutubeMcp/similarvideo/YouTubeCredentials.java)  
Kind: interface

## What it does

How requests to the YouTube Data API are authenticated. Feature 4.1 reads only public data, so an API key is enough (`ApiKeyCredentials`). Features that act for a signed-in user can provide an OAuth bearer implementation without changing any caller.

`apply` runs for every request, so an implementation can supply a fresh token each time.
