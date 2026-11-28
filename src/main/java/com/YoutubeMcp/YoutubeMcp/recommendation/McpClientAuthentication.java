package com.YoutubeMcp.YoutubeMcp.recommendation;

import java.util.List;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

final class McpClientAuthentication extends AbstractAuthenticationToken {
    private static final String PRINCIPAL = "local-mcp-client";

    private McpClientAuthentication() {
        super(List.of(new SimpleGrantedAuthority("ROLE_MCP_CLIENT")));
        setAuthenticated(true);
    }

    static McpClientAuthentication authenticated() {
        return new McpClientAuthentication();
    }

    @Override
    public Object getCredentials() {
        return null;
    }

    @Override
    public Object getPrincipal() {
        return PRINCIPAL;
    }
}
