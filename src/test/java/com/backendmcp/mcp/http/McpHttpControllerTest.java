package com.backendmcp.mcp.http;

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

class McpHttpControllerTest {

    @Test
    void testControllerConstruction() {
        McpHttpController controller = new McpHttpController(
                List.of(), Map.of(), Map.of()
        );
        assertNotNull(controller);
    }

    @Test
    void testHandleValidInitialize() throws Exception {
        McpHttpController controller = new McpHttpController(
                List.of(), Map.of(), Map.of()
        );

        String json = """
                {"jsonrpc":"2.0","id":1,"method":"initialize","params":{}}
                """;
        ResponseEntity<Object> response = controller.handle(json);

        assertNotNull(response);
        assertEquals(200, response.getStatusCodeValue());
        assertTrue(response.getBody().toString().contains("protocolVersion"));
    }

    @Test
    void testHandleReturnsNoContentForNotification() throws Exception {
        McpHttpController controller = new McpHttpController(
                List.of(), Map.of(), Map.of()
        );

        String json = """
                {"jsonrpc":"2.0","method":"notifications/initialized"}
                """;
        ResponseEntity<Object> response = controller.handle(json);

        assertNotNull(response);
        assertEquals(204, response.getStatusCodeValue());
    }

    @Test
    void testHandleUnknownMethod() throws Exception {
        McpHttpController controller = new McpHttpController(
                List.of(), Map.of(), Map.of()
        );

        String json = """
                {"jsonrpc":"2.0","id":2,"method":"unknown/method","params":{}}
                """;
        ResponseEntity<Object> response = controller.handle(json);

        assertNotNull(response);
        assertEquals(200, response.getStatusCodeValue());
        assertTrue(response.getBody().toString().contains("error"));
    }

    @Test
    void testSseEndpointReturnsEmitter() {
        McpHttpController controller = new McpHttpController(
                List.of(), Map.of(), Map.of()
        );

        Object emitter = controller.sse();
        assertNotNull(emitter);
    }

    @Test
    void testBroadcastDoesNotThrowOnEmpty() {
        McpHttpController controller = new McpHttpController(
                List.of(), Map.of(), Map.of()
        );

        // broadcast is package-private, accessible via same package
        controller.broadcast("test", "data");
        // Should not throw
    }

    @Test
    void testControllerHasRestControllerAnnotation() {
        McpHttpController controller = new McpHttpController(
                List.of(), Map.of(), Map.of()
        );
        RestController annotation = McpHttpController.class.getAnnotation(RestController.class);
        assertNotNull(annotation);
    }

    @Test
    void testRequestMappingAnnotation() {
        RequestMapping annotation = McpHttpController.class.getAnnotation(RequestMapping.class);
        assertNotNull(annotation);
        String[] paths = annotation.value();
        assertEquals(1, paths.length);
        assertEquals("/mcp", paths[0]);
    }
}
