package com.backendmcp.controller;

import com.backendmcp.mcp.McpRequestHandler;
import com.backendmcp.mcp.prompts.PromptsConfig;
import com.backendmcp.mcp.resources.ResourcesConfig;
import org.junit.jupiter.api.Test;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class DriftControllerTest {

    @Test
    void testControllerConstruction() {
        DriftController controller = new DriftController(
                List.of(), Map.of(), Map.of()
        );
        assertNotNull(controller);
    }

    @Test
    void testAnalyzeDriftMissingBackendRootReturnsBadRequest() {
        DriftController controller = new DriftController(
                List.of(), Map.of(), Map.of()
        );

        Map<String, String> request = Map.of("vaadinRoot", "/some/path");
        ResponseEntity<Map<String, Object>> response = controller.analyzeDrift(request);

        assertNotNull(response);
        assertEquals(400, response.getStatusCodeValue());
        assertEquals("backendRoot and vaadinRoot are required", response.getBody().get("error"));
    }

    @Test
    void testAnalyzeDriftMissingVaadinRootReturnsBadRequest() {
        DriftController controller = new DriftController(
                List.of(), Map.of(), Map.of()
        );

        Map<String, String> request = Map.of("backendRoot", "/some/path");
        ResponseEntity<Map<String, Object>> response = controller.analyzeDrift(request);

        assertNotNull(response);
        assertEquals(400, response.getStatusCodeValue());
        assertEquals("backendRoot and vaadinRoot are required", response.getBody().get("error"));
    }

    @Test
    void testAnalyzeDriftMissingBothReturnsBadRequest() {
        DriftController controller = new DriftController(
                List.of(), Map.of(), Map.of()
        );

        Map<String, String> request = Map.of();
        ResponseEntity<Map<String, Object>> response = controller.analyzeDrift(request);

        assertNotNull(response);
        assertEquals(400, response.getStatusCodeValue());
        assertEquals("backendRoot and vaadinRoot are required", response.getBody().get("error"));
    }

    @Test
    void testControllerHasRestControllerAnnotation() {
        RestController annotation = DriftController.class.getAnnotation(RestController.class);
        assertNotNull(annotation);
    }

    @Test
    void testRequestMappingAnnotation() {
        RequestMapping annotation = DriftController.class.getAnnotation(RequestMapping.class);
        assertNotNull(annotation);
        String[] paths = annotation.value();
        assertEquals(1, paths.length);
        assertEquals("/drift", paths[0]);
    }
}
