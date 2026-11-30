package com.YoutubeMcp.YoutubeMcp.similarvideo;

import java.io.IOException;
import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;

/** Adds the credentials to every outgoing YouTube request. */
public final class CredentialsInterceptor implements ClientHttpRequestInterceptor {

    private final YouTubeCredentials credentials;

    public CredentialsInterceptor(YouTubeCredentials credentials) {
        this.credentials = credentials;
    }

    @Override
    public ClientHttpResponse intercept(HttpRequest request, byte[] body, ClientHttpRequestExecution execution)
            throws IOException {
        credentials.apply(request.getHeaders());
        return execution.execute(request, body);
    }
}
