package com.backendmcp.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.ai.tool.ToolCallback;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class McpContractSmokeTest {
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void toolListingContainsRegisteredTools() throws Exception {
        ToolCallback ok = McpToolsConfig.tool("ok_tool", "desc", "{}", args -> "{\"ok\":true}");
        McpRequestHandler handler = new McpRequestHandler(List.of(ok), Map.of(), Map.of());
        String respStr = handler.handleRequest(mapper.writeValueAsString(Map.of(
                "jsonrpc", "2.0", "id", 1, "method", "tools/list")));
        JsonNode resp = mapper.readTree(respStr);
        assertEquals("2.0", resp.path("jsonrpc").asText());
        assertEquals(1, resp.path("id").asInt());
        JsonNode tools = resp.path("result").path("tools");
        assertTrue(tools.isArray());
        assertEquals("ok_tool", tools.get(0).path("name").asText());
    }

    @Test
    void toolCallReturnsStructuredErrorOnException() throws Exception {
        ToolCallback boom = McpToolsConfig.tool("boom", "desc", "{}", args -> { throw new RuntimeException("bad"); });
        McpRequestHandler handler = new McpRequestHandler(List.of(boom), Map.of(), Map.of());
        JsonNode resp = mapper.readTree(handler.handleRequest(mapper.writeValueAsString(Map.of(
                "jsonrpc", "2.0", "id", 2, "method", "tools/call",
                "params", Map.of("name", "boom", "arguments", Map.of())))));
        JsonNode err = mapper.readTree(resp.path("result").path("content").get(0).path("text").asText());
        assertEquals("TOOL_EXECUTION_ERROR", err.path("error").path("code").asText());
        assertTrue(err.path("error").path("message").asText().contains("bad"));
    }

    @Test
    void toolCallReturnsInvalidArgumentCode() throws Exception {
        ToolCallback bad = McpToolsConfig.tool("bad", "desc", "{}", args -> { throw new IllegalArgumentException("missing"); });
        McpRequestHandler handler = new McpRequestHandler(List.of(bad), Map.of(), Map.of());
        JsonNode resp = mapper.readTree(handler.handleRequest(mapper.writeValueAsString(Map.of(
                "jsonrpc", "2.0", "id", 3, "method", "tools/call",
                "params", Map.of("name", "bad", "arguments", Map.of())))));
        JsonNode err = mapper.readTree(resp.path("result").path("content").get(0).path("text").asText());
        assertEquals("INVALID_ARGUMENT", err.path("error").path("code").asText());
    }

    @Test
    void unknownToolReturnsJsonRpcError() throws Exception {
        McpRequestHandler handler = new McpRequestHandler(List.of(), Map.of(), Map.of());
        JsonNode resp = mapper.readTree(handler.handleRequest(mapper.writeValueAsString(Map.of(
                "jsonrpc", "2.0", "id", 4, "method", "tools/call",
                "params", Map.of("name", "missing", "arguments", Map.of())))));
        assertTrue(resp.has("error"));
    }
}
