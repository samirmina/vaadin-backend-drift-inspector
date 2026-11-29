package com.backendmcp.controller;

import com.backendmcp.mcp.McpRequestHandler;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class HealthControllerTest {

    private HealthController controller() {
        return new HealthController(new McpRequestHandler(List.of(), Map.of(), Map.of()));
    }

    @Test
    void testControllerConstruction() {
        assertNotNull(controller());
    }

    @Test
    void testLivenessReturnsUp() {
        ResponseEntity<Map<String, Object>> response = controller().liveness();
        assertEquals(200, response.getStatusCode().value());
        assertEquals("UP", response.getBody().get("status"));
        assertEquals("vaadin-backend-drift-inspector", response.getBody().get("service"));
        assertEquals("stdio+http", response.getBody().get("transport"));
    }

    @Test
    void testReadinessReturnsReady() {
        ResponseEntity<Map<String, Object>> response = controller().readiness();
        assertEquals(200, response.getStatusCode().value());
        assertEquals("READY", response.getBody().get("status"));
        assertEquals(0, response.getBody().get("tools"));
        assertEquals("2024-11-05", response.getBody().get("mcpVersion"));
    }

    @Test
    void testSseReturnsEmitter() {
        var emitter = controller().sse();
        assertNotNull(emitter);
        assertEquals(0L, emitter.getTimeout());
        assertNotNull(controller().sse());
    }

    @Test
    void testControllerHasRestControllerAnnotation() {
        assertNotNull(HealthController.class.getAnnotation(RestController.class));
    }

    @Test
    void testRequestMappingAnnotation() {
        RequestMapping annotation = HealthController.class.getAnnotation(RequestMapping.class);
        assertNotNull(annotation);
        assertEquals(1, annotation.value().length);
        assertEquals("/health", annotation.value()[0]);
    }
}
