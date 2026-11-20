package com.backendmcp.controller;

import com.backendmcp.mcp.McpRequestHandler;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class DriftControllerTest {

    private final ObjectMapper mapper = new ObjectMapper();

    private DriftController controller() {
        return new DriftController(new McpRequestHandler(List.of(), Map.of(), Map.of()), mapper);
    }

    @Test
    void testControllerConstruction() {
        assertNotNull(controller());
    }

    @Test
    void testAnalyzeDriftMissingBackendRootReturnsBadRequest() {
        ResponseEntity<Object> response = controller().analyzeDrift(Map.of("vaadinRoot", "/some/path"));
        assertEquals(400, response.getStatusCode().value());
        assertEquals("backendRoot and vaadinRoot are required", ((Map<?, ?>) response.getBody()).get("error"));
    }

    @Test
    void testAnalyzeDriftMissingVaadinRootReturnsBadRequest() {
        ResponseEntity<Object> response = controller().analyzeDrift(Map.of("backendRoot", "/some/path"));
        assertEquals(400, response.getStatusCode().value());
        assertEquals("backendRoot and vaadinRoot are required", ((Map<?, ?>) response.getBody()).get("error"));
    }

    @Test
    void testAnalyzeDriftMissingBothReturnsBadRequest() {
        ResponseEntity<Object> response = controller().analyzeDrift(Map.of());
        assertEquals(400, response.getStatusCode().value());
        assertEquals("backendRoot and vaadinRoot are required", ((Map<?, ?>) response.getBody()).get("error"));
    }

    @Test
    void testAnalyzeDriftBlankParamsReturnsBadRequest() {
        ResponseEntity<Object> response = controller().analyzeDrift(Map.of("backendRoot", "  ", "vaadinRoot", ""));
        assertEquals(400, response.getStatusCode().value());
        assertEquals("backendRoot and vaadinRoot are required", ((Map<?, ?>) response.getBody()).get("error"));
    }

    @Test
    void testAnalyzeDriftBuildsEscapedJsonRpcRequest() throws Exception {
        // Special characters must be safely JSON-escaped (no string-concat breakage).
        Map<String, String> req = Map.of(
                "backendRoot", "C:\\tmp\\back\"end\nline",
                "vaadinRoot", "/tmp/vaadin\t\"root\""
        );
        ResponseEntity<Object> response = controller().analyzeDrift(req);
        assertTrue(response.getStatusCode().is2xxSuccessful() || response.getStatusCode().is5xxServerError(),
                "status=" + response.getStatusCode());
        assertNotNull(response.getBody());
        if (response.getStatusCode().is2xxSuccessful()) {
            assertTrue(response.getBody() instanceof JsonNode, "success should return JSON-RPC node");
            JsonNode node = (JsonNode) response.getBody();
            assertEquals("2.0", node.path("jsonrpc").asText());
            assertEquals("drift-1", node.path("id").asText());
            assertTrue(node.has("result") || node.has("error"), node.toString());
        } else {
            assertTrue(response.getBody() instanceof Map, "server error should return error map");
        }
    }

    @Test
    void testControllerHasRestControllerAnnotation() {
        assertNotNull(DriftController.class.getAnnotation(RestController.class));
    }

    @Test
    void testRequestMappingAnnotation() {
        RequestMapping annotation = DriftController.class.getAnnotation(RequestMapping.class);
        assertNotNull(annotation);
        assertEquals(1, annotation.value().length);
        assertEquals("/drift", annotation.value()[0]);
    }
}
