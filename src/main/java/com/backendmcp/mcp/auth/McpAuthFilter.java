package com.backendmcp.mcp.auth;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * Bearer-token authentication filter for the MCP HTTP endpoint.
 * <p>
 * When {@code mcp.auth.enabled=true}, requests to the MCP HTTP endpoint must include
 * an {@code Authorization: Bearer <token>} header matching {@code mcp.auth.bearer-token}.
 * Stdino transport is exempt (local process, trusted by the MCP client host), matching
 * the model used by Google Workspace MCP and GitHub MCP where local stdio is trust
 * boundary and remote HTTP requires authentication.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class McpAuthFilter implements Filter {

    @Value("${mcp.auth.enabled:false}")
    private boolean authEnabled;

    @Value("${mcp.auth.bearer-token:}")
    private String bearerToken;

    private static final String MCP_PATH = "/mcp";

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;

        String path = httpRequest.getRequestURI();

        // Only protect the MCP endpoint; auth is disabled by default for local stdio use
        if (authEnabled && MCP_PATH.equals(path)) {
            String authHeader = httpRequest.getHeader("Authorization");
            if (authHeader == null || !authHeader.startsWith("Bearer ")) {
                httpResponse.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                httpResponse.setContentType("application/json");
                httpResponse.getWriter().write("{\"error\":\"missing or invalid Authorization header\"}");
                return;
            }
            String token = authHeader.substring("Bearer ".length());
            if (bearerToken == null || !bearerToken.equals(token)) {
                httpResponse.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                httpResponse.setContentType("application/json");
                httpResponse.getWriter().write("{\"error\":\"invalid bearer token\"}");
                return;
            }
        }

        chain.doFilter(request, response);
    }
}
