package com.backendmcp.mcp.http;

import com.backendmcp.mcp.McpRequestHandler;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class McpHttpControllerTest {

    private McpHttpController controller() {
        return new McpHttpController(new McpRequestHandler(List.of(), Map.of(), Map.of()));
    }

    @Test
    void testControllerConstruction() {
        assertNotNull(controller());
    }

    @Test
    void testHandleValidInitialize() throws Exception {
        String json = """
                {"jsonrpc":"2.0","id":1,"method":"initialize","params":{}}
                """;
        ResponseEntity<Object> response = controller().handle(json);
        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getBody().toString().contains("protocolVersion"));
    }

    @Test
    void testHandleReturnsNoContentForNotification() throws Exception {
        String json = """
                {"jsonrpc":"2.0","method":"notifications/initialized"}
                """;
        ResponseEntity<Object> response = controller().handle(json);
        assertEquals(204, response.getStatusCode().value());
    }

    @Test
    void testHandleUnknownMethod() throws Exception {
        String json = """
                {"jsonrpc":"2.0","id":2,"method":"unknown/method","params":{}}
                """;
        ResponseEntity<Object> response = controller().handle(json);
        assertEquals(200, response.getStatusCode().value());
        assertTrue(response.getBody().toString().contains("error"));
    }

    @Test
    void testHandleMissingMethodReturnsInvalidRequest() throws Exception {
        ResponseEntity<Object> response = controller().handle("{\"jsonrpc\":\"2.0\",\"id\":9}");
        assertEquals(200, response.getStatusCode().value());
        String body = String.valueOf(response.getBody());
        assertTrue(body.contains("-32600") || body.contains("Invalid Request"), body);
    }

    @Test
    void testSseEndpointReturnsEmitter() {
        assertNotNull(controller().sse());
    }

    @Test
    void testBroadcastDoesNotThrowOnEmpty() {
        controller().broadcast("test", "data");
    }

    @Test
    void testControllerHasRestControllerAnnotation() {
        assertNotNull(McpHttpController.class.getAnnotation(RestController.class));
    }

    @Test
    void testRequestMappingAnnotation() {
        RequestMapping annotation = McpHttpController.class.getAnnotation(RequestMapping.class);
        assertNotNull(annotation);
        assertEquals(1, annotation.value().length);
        assertEquals("/mcp", annotation.value()[0]);
    }
}
