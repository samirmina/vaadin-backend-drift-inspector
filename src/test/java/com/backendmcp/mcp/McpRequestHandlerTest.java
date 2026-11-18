package com.backendmcp.mcp;

import com.backendmcp.mcp.prompts.PromptsConfig;
import com.backendmcp.mcp.resources.ResourcesConfig;
import org.junit.jupiter.api.Test;
import org.springframework.ai.tool.ToolCallback;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class McpRequestHandlerTest {

    private List<ToolCallback> emptyCallbacks() {
        return List.of();
    }

    private Map<String, ResourcesConfig.ResourceTemplate> emptyResourceTemplates() {
        return Map.of();
    }

    private Map<String, PromptsConfig.PromptTemplate> emptyPromptTemplates() {
        return Map.of();
    }

    @Test
    void testHandlerConstruction() {
        McpRequestHandler handler = new McpRequestHandler(
                emptyCallbacks(), emptyResourceTemplates(), emptyPromptTemplates()
        );
        assertNotNull(handler);
    }

    @Test
    void testHandleInitialize() throws Exception {
        McpRequestHandler handler = new McpRequestHandler(
                emptyCallbacks(), emptyResourceTemplates(), emptyPromptTemplates()
        );

        String request = """
                {"jsonrpc":"2.0","id":1,"method":"initialize","params":{}}
                """;
        String response = handler.handleRequest(request);

        assertNotNull(response);
        assertTrue(response.contains("jsonrpc"));
        assertTrue(response.contains("2.0"));
        assertTrue(response.contains("protocolVersion"));
        assertTrue(response.contains("vaadin-backend-drift-inspector"));
        assertTrue(response.contains("instructions"));
    }

    @Test
    void testHandleToolsList() throws Exception {
        McpRequestHandler handler = new McpRequestHandler(
                emptyCallbacks(), emptyResourceTemplates(), emptyPromptTemplates()
        );

        String request = """
                {"jsonrpc":"2.0","id":2,"method":"tools/list","params":{}}
                """;
        String response = handler.handleRequest(request);

        assertNotNull(response);
        assertTrue(response.contains("tools"));
        assertTrue(response.contains("[]"));
    }

    @Test
    void testHandleUnknownMethod() throws Exception {
        McpRequestHandler handler = new McpRequestHandler(
                emptyCallbacks(), emptyResourceTemplates(), emptyPromptTemplates()
        );

        String request = """
                {"jsonrpc":"2.0","id":3,"method":"unknown/method","params":{}}
                """;
        String response = handler.handleRequest(request);

        assertNotNull(response);
        assertTrue(response.contains("error"));
        assertTrue(response.contains("Method not found"));
    }

    @Test
    void testHandleMissingMethod() throws Exception {
        McpRequestHandler handler = new McpRequestHandler(
                emptyCallbacks(), emptyResourceTemplates(), emptyPromptTemplates()
        );

        String request = """
                {"jsonrpc":"2.0","id":4,"params":{}}
                """;
        String response = handler.handleRequest(request);

        assertNotNull(response);
        assertTrue(response.contains("error"));
        assertTrue(response.contains("Invalid Request"));
    }

    @Test
    void testHandleNotificationInitializedReturnsNull() throws Exception {
        McpRequestHandler handler = new McpRequestHandler(
                emptyCallbacks(), emptyResourceTemplates(), emptyPromptTemplates()
        );

        String request = """
                {"jsonrpc":"2.0","method":"notifications/initialized"}
                """;
        String response = handler.handleRequest(request);

        assertNull(response, "Notification should return null (no response needed)");
    }

    @Test
    void testHandleToolsCallUnknownTool() throws Exception {
        McpRequestHandler handler = new McpRequestHandler(
                emptyCallbacks(), emptyResourceTemplates(), emptyPromptTemplates()
        );

        String request = """
                {"jsonrpc":"2.0","id":5,"method":"tools/call","params":{"name":"unknown_tool","arguments":{}}}
                """;
        String response = handler.handleRequest(request);

        assertNotNull(response);
        assertTrue(response.contains("error"));
        assertTrue(response.contains("Unknown tool"));
    }

    @Test
    void testHandleResourcesList() throws Exception {
        McpRequestHandler handler = new McpRequestHandler(
                emptyCallbacks(), emptyResourceTemplates(), emptyPromptTemplates()
        );

        String request = """
                {"jsonrpc":"2.0","id":6,"method":"resources/list","params":{}}
                """;
        String response = handler.handleRequest(request);

        assertNotNull(response);
        assertTrue(response.contains("resources"));
    }

    @Test
    void testHandlePromptsList() throws Exception {
        McpRequestHandler handler = new McpRequestHandler(
                emptyCallbacks(), emptyResourceTemplates(), emptyPromptTemplates()
        );

        String request = """
                {"jsonrpc":"2.0","id":7,"method":"prompts/list","params":{}}
                """;
        String response = handler.handleRequest(request);

        assertNotNull(response);
        assertTrue(response.contains("prompts"));
    }
}
