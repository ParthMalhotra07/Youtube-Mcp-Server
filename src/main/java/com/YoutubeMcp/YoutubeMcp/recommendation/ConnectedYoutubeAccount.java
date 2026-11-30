package com.YoutubeMcp.YoutubeMcp.recommendation;

import java.util.concurrent.atomic.AtomicReference;

/** Tracks the Google account connected to this single-user local server process. */
public final class ConnectedYoutubeAccount {
    private final AtomicReference<String> principalName = new AtomicReference<>();

    public void connect(String principal) {
        principalName.set(principal);
    }

    public void disconnect(String principal) {
        principalName.compareAndSet(principal, null);
    }

    public String principalName() {
        return principalName.get();
    }
}
