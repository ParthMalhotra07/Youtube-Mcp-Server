package com.YoutubeMcp.YoutubeMcp.recommendation;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/** Authenticates Antigravity's local MCP calls with a per-run bearer token. */
final class McpBearerTokenFilter extends OncePerRequestFilter {
    private final byte[] expectedToken;

    McpBearerTokenFilter(String token) {
        this.expectedToken = token == null ? new byte[0] : token.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !"/mcp".equals(request.getServletPath());
    }

    @Override
    protected boolean shouldNotFilterAsyncDispatch() {
        return false;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (expectedToken.length > 0 && header != null && header.startsWith("Bearer ")) {
            byte[] supplied = header.substring(7).getBytes(StandardCharsets.UTF_8);
            if (MessageDigest.isEqual(expectedToken, supplied)) {
                var context = SecurityContextHolder.createEmptyContext();
                context.setAuthentication(McpClientAuthentication.authenticated());
                SecurityContextHolder.setContext(context);
            }
        }
        chain.doFilter(request, response);
    }
}
