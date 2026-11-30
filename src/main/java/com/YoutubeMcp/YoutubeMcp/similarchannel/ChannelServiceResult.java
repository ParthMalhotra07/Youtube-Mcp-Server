package com.YoutubeMcp.YoutubeMcp.similarchannel;

/** Sealed result type for channel-service calls: Success or Failure, never null. */
public sealed interface ChannelServiceResult<T> {

    record Success<T>(T value) implements ChannelServiceResult<T> {}

    record Failure<T>(ChannelErrorCode code, String message) implements ChannelServiceResult<T> {}

    static <T> ChannelServiceResult<T> success(T value) {
        return new Success<>(value);
    }

    static <T> ChannelServiceResult<T> failure(ChannelErrorCode code) {
        return new Failure<>(code, code.message());
    }

    static <T> ChannelServiceResult<T> failure(ChannelErrorCode code, String message) {
        return new Failure<>(code, message);
    }
}

