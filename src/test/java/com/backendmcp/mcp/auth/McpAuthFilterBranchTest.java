package com.backendmcp.mcp.auth;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.IOException;
import java.lang.reflect.Field;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class McpAuthFilterBranchTest {

    private static void set(Object target, String field, Object value) throws Exception {
        Field f = McpAuthFilter.class.getDeclaredField(field);
        f.setAccessible(true);
        f.set(target, value);
    }

    @Test
    void authDisabledPassesThroughAnyPath() throws Exception {
        McpAuthFilter filter = new McpAuthFilter();
        set(filter, "authEnabled", false);
        set(filter, "bearerToken", "secret");

        MockHttpServletRequest req = new MockHttpServletRequest("POST", "/mcp");
        MockHttpServletResponse res = new MockHttpServletResponse();
        AtomicBoolean chained = new AtomicBoolean(false);
        FilterChain chain = (request, response) -> chained.set(true);

        filter.doFilter(req, res, chain);

        assertTrue(chained.get());
        assertEquals(200, res.getStatus());
    }

    @Test
    void authEnabledNonMcpPathPassesThrough() throws Exception {
        McpAuthFilter filter = new McpAuthFilter();
        set(filter, "authEnabled", true);
        set(filter, "bearerToken", "secret");

        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/health");
        MockHttpServletResponse res = new MockHttpServletResponse();
        AtomicBoolean chained = new AtomicBoolean(false);
        FilterChain chain = (request, response) -> chained.set(true);

        filter.doFilter(req, res, chain);

        assertTrue(chained.get());
        assertEquals(200, res.getStatus());
    }

    @Test
    void missingAuthorizationHeaderReturns401() throws Exception {
        McpAuthFilter filter = new McpAuthFilter();
        set(filter, "authEnabled", true);
        set(filter, "bearerToken", "secret");

        MockHttpServletRequest req = new MockHttpServletRequest("POST", "/mcp");
        MockHttpServletResponse res = new MockHttpServletResponse();
        AtomicBoolean chained = new AtomicBoolean(false);
        FilterChain chain = (request, response) -> chained.set(true);

        filter.doFilter(req, res, chain);

        assertFalse(chained.get());
        assertEquals(401, res.getStatus());
        assertTrue(res.getContentAsString().contains("missing or invalid Authorization header"));
        assertTrue(String.valueOf(res.getContentType()).contains("application/json"));
    }

    @Test
    void nonBearerAuthorizationHeaderReturns401() throws Exception {
        McpAuthFilter filter = new McpAuthFilter();
        set(filter, "authEnabled", true);
        set(filter, "bearerToken", "secret");

        MockHttpServletRequest req = new MockHttpServletRequest("POST", "/mcp");
        req.addHeader("Authorization", "Basic abc");
        MockHttpServletResponse res = new MockHttpServletResponse();
        AtomicBoolean chained = new AtomicBoolean(false);
        FilterChain chain = (request, response) -> chained.set(true);

        filter.doFilter(req, res, chain);

        assertFalse(chained.get());
        assertEquals(401, res.getStatus());
    }

    @Test
    void wrongBearerTokenReturns401() throws Exception {
        McpAuthFilter filter = new McpAuthFilter();
        set(filter, "authEnabled", true);
        set(filter, "bearerToken", "secret");

        MockHttpServletRequest req = new MockHttpServletRequest("POST", "/mcp");
        req.addHeader("Authorization", "Bearer wrong");
        MockHttpServletResponse res = new MockHttpServletResponse();
        AtomicBoolean chained = new AtomicBoolean(false);
        FilterChain chain = (request, response) -> chained.set(true);

        filter.doFilter(req, res, chain);

        assertFalse(chained.get());
        assertEquals(401, res.getStatus());
        assertTrue(res.getContentAsString().contains("invalid bearer token"));
    }

    @Test
    void nullConfiguredTokenRejectsBearer() throws Exception {
        McpAuthFilter filter = new McpAuthFilter();
        set(filter, "authEnabled", true);
        set(filter, "bearerToken", null);

        MockHttpServletRequest req = new MockHttpServletRequest("POST", "/mcp");
        req.addHeader("Authorization", "Bearer anything");
        MockHttpServletResponse res = new MockHttpServletResponse();
        AtomicBoolean chained = new AtomicBoolean(false);
        FilterChain chain = (request, response) -> chained.set(true);

        filter.doFilter(req, res, chain);

        assertFalse(chained.get());
        assertEquals(401, res.getStatus());
    }

    @Test
    void correctBearerTokenPassesThrough() throws Exception {
        McpAuthFilter filter = new McpAuthFilter();
        set(filter, "authEnabled", true);
        set(filter, "bearerToken", "secret");

        MockHttpServletRequest req = new MockHttpServletRequest("POST", "/mcp");
        req.addHeader("Authorization", "Bearer secret");
        MockHttpServletResponse res = new MockHttpServletResponse();
        AtomicBoolean chained = new AtomicBoolean(false);
        FilterChain chain = (request, response) -> chained.set(true);

        filter.doFilter(req, res, chain);

        assertTrue(chained.get());
        assertEquals(200, res.getStatus());
    }
}
