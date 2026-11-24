package com.YoutubeMcp.YoutubeMcp.similarvideo;

/**
 * Thrown before any API call when a request would use more quota than the local daily budget
 * has left (NFR-P04). The numbers are available for logging; the message is fixed text.
 */
public class QuotaBudgetExceededException extends YouTubeApiException {

    private final int required;
    private final int remaining;

    public QuotaBudgetExceededException(int required, int remaining) {
        super(ErrorCode.QUOTA_BUDGET_EXCEEDED);
        this.required = required;
        this.remaining = remaining;
    }

    public int required() {
        return required;
    }

    public int remaining() {
        return remaining;
    }
}
