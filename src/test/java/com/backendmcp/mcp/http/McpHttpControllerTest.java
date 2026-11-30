package com.backendmcp.mcp.http;

import com.backendmcp.mcp.McpRequestHandler;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class McpHttpControllerTest {
    @Test
    void handleNullBodyReturnsParseError() throws Exception {
        McpRequestHandler h = new McpRequestHandler(List.of(), Map.of(), Map.of());
        McpHttpController c = new McpHttpController(h);
        ResponseEntity<Object> r = c.handle(null, null);
        assertEquals(400, r.getStatusCode().value());
        assertTrue(String.valueOf(r.getBody()).contains("-32700"));
    }

    @Test
    void handleBlankBodyReturnsParseError() throws Exception {
        McpHttpController c = new McpHttpController(new McpRequestHandler(List.of(), Map.of(), Map.of()));
        ResponseEntity<Object> r = c.handle("   ", null);
        assertEquals(400, r.getStatusCode().value());
    }

    @Test
    void handleNotificationReturnsNoContentAndEchoesSession() throws Exception {
        McpHttpController c = new McpHttpController(new McpRequestHandler(List.of(), Map.of(), Map.of()));
        ResponseEntity<Object> r = c.handle("{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}", "sess-1");
        assertEquals(204, r.getStatusCode().value());
        assertEquals("sess-1", r.getHeaders().getFirst("MCP-Session-Id"));
    }

    @Test
    void handleRequestReturnsOkAndEchoesSession() throws Exception {
        McpHttpController c = new McpHttpController(new McpRequestHandler(List.of(), Map.of(), Map.of()));
        ResponseEntity<Object> r = c.handle("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/list\"}", "sess-2");
        assertEquals(200, r.getStatusCode().value());
        assertEquals("sess-2", r.getHeaders().getFirst("MCP-Session-Id"));
        assertTrue(String.valueOf(r.getBody()).contains("\"result\""));
    }

    @Test
    void handleRequestNoSessionOmitsHeader() throws Exception {
        McpHttpController c = new McpHttpController(new McpRequestHandler(List.of(), Map.of(), Map.of()));
        ResponseEntity<Object> r = c.handle("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/list\"}", " ");
        assertEquals(200, r.getStatusCode().value());
        assertNull(r.getHeaders().getFirst("MCP-Session-Id"));
    }

    @Test
    void sseReturnsEmitter() {
        McpHttpController c = new McpHttpController(new McpRequestHandler(List.of(), Map.of(), Map.of()));
        SseEmitter e = c.sse();
        assertNotNull(e);
    }

    @Test
    void broadcastDoesNotThrow() {
        McpHttpController c = new McpHttpController(new McpRequestHandler(List.of(), Map.of(), Map.of()));
        c.sse();
        c.broadcast("log", "{\"msg\":\"hi\"}");
    }
}
