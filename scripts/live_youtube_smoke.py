"""Read one public YouTube resource. Budget: one Data API quota unit per run."""

import http.client
import json
import os


def main():
    api_key = os.environ.get("YOUTUBE_API_KEY", "").strip()
    if not api_key:
        print("SKIP: set the YOUTUBE_API_KEY repository secret to enable the live check.")
        return 0

    connection = http.client.HTTPSConnection("www.googleapis.com", timeout=15)
    try:
        connection.request(
            "GET",
            "/youtube/v3/videoCategories?part=snippet&regionCode=IN&fields=items(id,snippet/title)",
            headers={"X-Goog-Api-Key": api_key},
        )
        with connection.getresponse() as response:
            if response.status != 200:
                print(f"FAIL: YouTube returned HTTP {response.status}.")
                return 1
            categories = json.load(response)["items"]
    except (OSError, http.client.HTTPException, ValueError, KeyError, TypeError):
        print("FAIL: unable to read the YouTube category response.")
        return 1
    finally:
        connection.close()

    if not isinstance(categories, list) or not categories:
        print("FAIL: YouTube returned no category items.")
        return 1
    print("PASS: read public video category metadata in one request.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
