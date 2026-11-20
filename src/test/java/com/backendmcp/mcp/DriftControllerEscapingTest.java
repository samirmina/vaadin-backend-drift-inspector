package com.backendmcp.mcp;

import com.backendmcp.controller.DriftController;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class DriftControllerEscapingTest {

    @Test
    void nullRequestBodyReturnsBadRequest() {
        DriftController c = new DriftController(new McpRequestHandler(List.of(), Map.of(), Map.of()), new ObjectMapper());
        ResponseEntity<Object> r = c.analyzeDrift(null);
        assertEquals(400, r.getStatusCode().value());
    }

    @Test
    void escapedPathsDoNotBreakJsonRpcEnvelope() throws Exception {
        DriftController c = new DriftController(new McpRequestHandler(List.of(), Map.of(), Map.of()), new ObjectMapper());
        Map<String, String> req = new HashMap<>();
        req.put("backendRoot", "C:\\a\\b\\\"q\\n\r\t");
        req.put("vaadinRoot", "/x/\"y\"/z");
        ResponseEntity<Object> r = c.analyzeDrift(req);
        assertNotNull(r.getBody());
        if (r.getBody() instanceof JsonNode node) {
            assertEquals("2.0", node.path("jsonrpc").asText());
            assertEquals("drift-1", node.path("id").asText());
        }
    }
}
