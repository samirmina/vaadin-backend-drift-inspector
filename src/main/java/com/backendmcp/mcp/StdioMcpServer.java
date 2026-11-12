package com.backendmcp.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.List;
import java.util.Map;

/**
 * Minimal stdio JSON-RPC MCP server.
 * <p>
 * Reads JSON-RPC requests from stdin, handles {@code initialize}, {@code tools/list},
 * and {@code tools/call}, and writes JSON-RPC responses to stdout. Tool execution is
 * delegated to the {@link ToolCallback} beans provided by {@link McpToolsConfig}.
 * <p>
 * This bypasses {@link org.springframework.ai.mcp.server.autoconfigure.McpServerAutoConfiguration}
 * entirely, because MCP SDK 0.18.2's stdio transport does not return responses for
 * {@code tools/list} and {@code tools/call} (confirmed via bytecode analysis and live
 * testing).
 */
@Component
@Order(1)
public class StdioMcpServer implements CommandLineRunner {

    private static final String METHOD_INITIALIZE = "initialize";
    private static final String METHOD_INITIALIZED = "initialized";
    private static final String METHOD_TOOLS_LIST = "tools/list";
    private static final String METHOD_TOOLS_CALL = "tools/call";

    private final ObjectMapper objectMapper;
    private final List<ToolCallback> toolCallbacks;

    public StdioMcpServer(List<ToolCallback> toolCallbacks) {
        this.objectMapper = new ObjectMapper();
        this.toolCallbacks = toolCallbacks;
    }

    @Override
    public void run(String... args) throws Exception {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(System.in))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.isEmpty()) {
                    continue;
                }
                try {
                    JsonNode request = objectMapper.readTree(trimmed);
                    ObjectNode response = handleRequest(request);
                    if (response != null) {
                        System.out.println(objectMapper.writeValueAsString(response));
                        System.out.flush();
                    }
                } catch (Exception e) {
                    System.err.println("Error handling MCP request: " + e.getMessage());
                }
            }
        }
    }

    private ObjectNode handleRequest(JsonNode request) {
        if (!request.has("method")) {
            return errorResponse(null, -32600, "Invalid Request: missing method");
        }

        String method = request.get("method").asText();
        JsonNode idNode = request.get("id");
        JsonNode params = request.get("params");

        switch (method) {
            case METHOD_INITIALIZE:
                return handleInitialize(idNode);
            case METHOD_INITIALIZED:
                return null; // notification: no response
            case METHOD_TOOLS_LIST:
                return handleToolsList(idNode);
            case METHOD_TOOLS_CALL:
                return handleToolsCall(params, idNode);
            default:
                return errorResponse(idNode, -32601, "Method not found: " + method);
        }
    }

    private ObjectNode handleInitialize(JsonNode idNode) {
        ObjectNode result = objectMapper.createObjectNode();
        ObjectNode capabilities = objectMapper.createObjectNode();
        capabilities.putObject("logging");
        ObjectNode toolsCap = objectMapper.createObjectNode();
        toolsCap.put("listChanged", false);
        capabilities.set("tools", toolsCap);
        result.set("capabilities", capabilities);

        ObjectNode serverInfo = objectMapper.createObjectNode();
        serverInfo.put("name", "vaadin-backend-drift-inspector");
        serverInfo.put("version", "1.0.0");
        result.set("serverInfo", serverInfo);

        return successResponse(idNode, result);
    }

    private ObjectNode handleToolsList(JsonNode idNode) {
        ArrayNode tools = objectMapper.createArrayNode();
        for (ToolCallback callback : toolCallbacks) {
            ToolDefinition def = callback.getToolDefinition();
            ObjectNode tool = objectMapper.createObjectNode();
            tool.put("name", def.name());
            tool.put("description", def.description());
            if (def.inputSchema() != null && !def.inputSchema().isBlank()) {
                try {
                    tool.set("inputSchema", objectMapper.readTree(def.inputSchema()));
                } catch (Exception ignored) {
                    tool.put("inputSchema", objectMapper.createObjectNode());
                }
            } else {
                tool.put("inputSchema", objectMapper.createObjectNode());
            }
            tools.add(tool);
        }

        ObjectNode result = objectMapper.createObjectNode();
        result.set("tools", tools);
        return successResponse(idNode, result);
    }

    private ObjectNode handleToolsCall(JsonNode params, JsonNode idNode) {
        if (params == null || !params.has("name")) {
            return errorResponse(idNode, -32602, "Invalid params: missing name");
        }

        String toolName = params.get("name").asText();
        JsonNode arguments = params.get("arguments");

        ToolCallback callback = toolCallbacks.stream()
                .filter(c -> c.getToolDefinition().name().equals(toolName))
                .findFirst()
                .orElse(null);

        if (callback == null) {
            return errorResponse(idNode, -32602, "Unknown tool: " + toolName);
        }

        try {
            String inputJson = (arguments != null) ? objectMapper.writeValueAsString(arguments) : "{}";
            String resultJson = callback.call(inputJson);
            ObjectNode result;
            try {
                result = objectMapper.readValue(resultJson, ObjectNode.class);
            } catch (Exception ignored) {
                result = objectMapper.createObjectNode();
                result.put("result", resultJson.trim());
            }
            return successResponse(idNode, result);
        } catch (Exception e) {
            return errorResponse(idNode, -32603, "Internal error: " + e.getMessage());
        }
    }

    private ObjectNode successResponse(JsonNode idNode, ObjectNode result) {
        ObjectNode response = objectMapper.createObjectNode();
        response.put("jsonrpc", "2.0");
        if (idNode != null) {
            response.set("id", idNode);
        }
        response.set("result", result);
        return response;
    }

    private ObjectNode errorResponse(JsonNode idNode, int code, String message) {
        ObjectNode response = objectMapper.createObjectNode();
        response.put("jsonrpc", "2.0");
        if (idNode != null) {
            response.set("id", idNode);
        }
        ObjectNode error = objectMapper.createObjectNode();
        error.put("code", code);
        error.put("message", message);
        response.set("error", error);
        return response;
    }
}
