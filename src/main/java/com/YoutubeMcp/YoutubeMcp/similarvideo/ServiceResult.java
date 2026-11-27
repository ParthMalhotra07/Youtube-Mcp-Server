package com.YoutubeMcp.YoutubeMcp.similarvideo;

/**
 * The outcome of a request: either a value or a failure with an {@link ErrorCode} and a message a
 * person can read (SRS 3.1). Callers handle both cases with a {@code switch}, so a failure can never
 * be forgotten and nothing is thrown across the tool boundary.
 */
public sealed interface ServiceResult<T> permits ServiceResult.Success, ServiceResult.Failure {

    static <T> ServiceResult<T> success(T value) {
        return new Success<>(value);
    }

    static <T> ServiceResult<T> failure(ErrorCode code) {
        return new Failure<>(code, code.message());
    }

    record Success<T>(T value) implements ServiceResult<T> {
    }

    /**
     * @param code machine-readable reason
     * @param message what went wrong and, where possible, what the user can do; never contains raw
     *                input, response bodies, URLs or credentials
     */
    record Failure<T>(ErrorCode code, String message) implements ServiceResult<T> {
    }
}
