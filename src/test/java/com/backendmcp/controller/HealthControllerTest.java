package com.backendmcp.controller;

import com.backendmcp.mcp.McpRequestHandler;
import com.backendmcp.mcp.prompts.PromptsConfig;
import com.backendmcp.mcp.resources.ResourcesConfig;
import org.junit.jupiter.api.Test;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class HealthControllerTest {

    @Test
    void testControllerConstruction() {
        HealthController controller = new HealthController(
                List.of(), Map.of(), Map.of()
        );
        assertNotNull(controller);
    }

    @Test
    void testLivenessReturnsUp() {
        HealthController controller = new HealthController(
                List.of(), Map.of(), Map.of()
        );

        ResponseEntity<Map<String, Object>> response = controller.liveness();

        assertNotNull(response);
        assertEquals(200, response.getStatusCodeValue());
        assertEquals("UP", response.getBody().get("status"));
        assertEquals("vaadin-backend-drift-inspector", response.getBody().get("service"));
        assertEquals("stdio+http", response.getBody().get("transport"));
    }

    @Test
    void testReadinessReturnsReady() {
        HealthController controller = new HealthController(
                List.of(), Map.of(), Map.of()
        );

        ResponseEntity<Map<String, Object>> response = controller.readiness();

        assertNotNull(response);
        assertEquals(200, response.getStatusCodeValue());
        assertEquals("READY", response.getBody().get("status"));
        assertEquals(26, response.getBody().get("tools"));
        assertEquals("2025-06-18", response.getBody().get("mcpVersion"));
    }

    @Test
    void testSseReturnsEmitter() {
        HealthController controller = new HealthController(
                List.of(), Map.of(), Map.of()
        );

        Object emitter = controller.sse();
        assertNotNull(emitter);
    }

    @Test
    void testControllerHasRestControllerAnnotation() {
        RestController annotation = HealthController.class.getAnnotation(RestController.class);
        assertNotNull(annotation);
    }

    @Test
    void testRequestMappingAnnotation() {
        RequestMapping annotation = HealthController.class.getAnnotation(RequestMapping.class);
        assertNotNull(annotation);
        String[] paths = annotation.value();
        assertEquals(1, paths.length);
        assertEquals("/health", paths[0]);
    }
}
