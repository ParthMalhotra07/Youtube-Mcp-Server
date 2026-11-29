package com.YoutubeMcp.YoutubeMcp.similarvideo;

/**
 * The video is private, deleted or otherwise unavailable. The API returns an empty result
 * for all of these, so they cannot be told apart.
 */
public class VideoUnavailableException extends YouTubeApiException {

    public VideoUnavailableException() {
        super(ErrorCode.VIDEO_UNAVAILABLE);
    }
}
