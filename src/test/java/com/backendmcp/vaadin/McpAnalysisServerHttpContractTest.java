package com.backendmcp.vaadin;

import com.backendmcp.controller.DriftController;
import com.backendmcp.controller.HealthController;
import com.backendmcp.mcp.McpRequestHandler;
import com.backendmcp.mcp.http.McpHttpController;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * HTTP contract tests for the MCP analysis server runtime.
 * <p>
 * Replaces legacy Vaadin UI/Playwright assumptions (UI routes like /, /drift page,
 * /capability-map, /security/scan, /navigation) with deterministic checks against the
 * actual HTTP endpoints/controllers exposed by this server: /health, /health/ready,
 * /mcp (JSON-RPC over HTTP), and /drift (analysis request contract).
 * <p>
 * No browser, no external app, and no servlet container are required.
 */
class McpAnalysisServerHttpContractTest {

    private final ObjectMapper mapper = new ObjectMapper();

    private McpRequestHandler handler() {
        return new McpRequestHandler(java.util.List.of(), Map.of(), Map.of());
    }

    @Test
    void serverLivenessContract_replacesMainViewLoadAssumption() {
        HealthController controller = new HealthController(handler());
        ResponseEntity<Map<String, Object>> response = controller.liveness();

        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertEquals("UP", response.getBody().get("status"));
        assertEquals("vaadin-backend-drift-inspector", response.getBody().get("service"));
        assertEquals("stdio+http", response.getBody().get("transport"));
    }

    @Test
    void serverReadinessContract_replacesHealthEndpointPageAssumption() {
        HealthController controller = new HealthController(handler());
        ResponseEntity<Map<String, Object>> response = controller.readiness();

        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertEquals("READY", response.getBody().get("status"));
        assertEquals(0, ((Number) response.getBody().get("tools")).intValue());
        assertEquals("2024-11-05", response.getBody().get("mcpVersion"));
    }

    @Test
    void driftEndpointContract_replacesDriftPageAssumption() {
        DriftController controller = new DriftController(handler(), mapper);

        ResponseEntity<Object> missingVaadin = controller.analyzeDrift(Map.of("backendRoot", "/tmp/backend"));
        assertEquals(400, missingVaadin.getStatusCode().value());
        assertEquals("backendRoot and vaadinRoot are required", ((Map<?, ?>) missingVaadin.getBody()).get("error"));

        ResponseEntity<Object> missingBoth = controller.analyzeDrift(Map.of());
        assertEquals(400, missingBoth.getStatusCode().value());
        assertEquals("backendRoot and vaadinRoot are required", ((Map<?, ?>) missingBoth.getBody()).get("error"));
    }

    @Test
    void mcpInitializeContract_replacesCapabilityMapPageAssumption() throws Exception {
        McpHttpController controller = new McpHttpController(handler());
        String init = "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\",\"params\":{\"protocolVersion\":\"2024-11-05\",\"capabilities\":{},\"clientInfo\":{\"name\":\"contract-test\",\"version\":\"1.0\"}}}";

        ResponseEntity<Object> response = controller.handle(init, null);

        assertEquals(200, response.getStatusCode().value());
        String body = String.valueOf(response.getBody());
        assertTrue(body.contains("\"jsonrpc\":\"2.0\""), "initialize must return JSON-RPC response");
        assertTrue(body.contains("\"protocolVersion\""), "initialize must advertise protocolVersion");
        assertTrue(body.contains("vaadin-backend-drift-inspector"), "serverInfo must identify MCP analysis server");
        assertTrue(body.contains("\"tools\""), "capabilities must include tools");
    }

    @Test
    void mcpToolsListContract_replacesSecurityScanPageAssumption() throws Exception {
        McpHttpController controller = new McpHttpController(handler());
        String init = "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\",\"params\":{}}";
        String list = "{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/list\",\"params\":{}}";

        controller.handle(init, null);
        ResponseEntity<Object> response = controller.handle(list, null);

        assertEquals(200, response.getStatusCode().value());
        String body = String.valueOf(response.getBody());
        assertTrue(body.contains("\"tools\""), "tools/list must return tools array");
        assertTrue(body.contains("\"result\""), "tools/list must return JSON-RPC result");
    }

    @Test
    void mcpNotificationAndSseContract_replacesNavigationPageAssumption() throws Exception {
        McpRequestHandler h = handler();
        McpHttpController mcp = new McpHttpController(h);
        HealthController health = new HealthController(h);

        ResponseEntity<Object> notification = mcp.handle("{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}", null);
        assertEquals(204, notification.getStatusCode().value(), "JSON-RPC notifications must produce no HTTP body");

        SseEmitter mcpSse = mcp.sse();
        SseEmitter healthSse = health.sse();
        assertNotNull(mcpSse, "MCP HTTP transport must provide SSE endpoint");
        assertNotNull(healthSse, "Health controller must provide SSE endpoint");
    }
}
