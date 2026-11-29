package com.backendmcp.mcp;

import com.backendmcp.mcp.prompts.PromptsConfig.PromptArgument;
import com.backendmcp.mcp.prompts.PromptsConfig.PromptTemplate;
import com.backendmcp.mcp.resources.ResourcesConfig.ResourceTemplate;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Shared MCP JSON-RPC request handler used by both the stdio transport
 * ({@link StdioMcpServer}) and the Streamable HTTP transport ({@link McpHttpController}).
 * <p>
 * Handles {@code initialize}, {@code notifications/initialized}, {@code tools/list},
 * {@code tools/call}, {@code resources/list}, {@code resources/read}, {@code prompts/list},
 * and {@code prompts/get}. Returns raw JSON-RPC response strings; callers are responsible
 * for writing them to stdout (stdio) or an HTTP response body (Streamable HTTP).
 */
@Component
public class McpRequestHandler {

    private static final String METHOD_INITIALIZE = "initialize";
    private static final String METHOD_INITIALIZED = "notifications/initialized";
    private static final String METHOD_TOOLS_LIST = "tools/list";
    private static final String METHOD_TOOLS_CALL = "tools/call";
    private static final String METHOD_RESOURCES_LIST = "resources/list";
    private static final String METHOD_RESOURCES_READ = "resources/read";
    private static final String METHOD_PROMPTS_LIST = "prompts/list";
    private static final String METHOD_PROMPTS_GET = "prompts/get";

    private final ObjectMapper objectMapper;
    private final List<ToolCallback> toolCallbacks;
    private final Map<String, ResourceTemplate> resourceTemplates;
    private final Map<String, PromptTemplate> promptTemplates;

    @Autowired
    public McpRequestHandler(List<ToolCallback> toolCallbacks,
                             Map<String, ResourceTemplate> resourceTemplates,
                             Map<String, PromptTemplate> promptTemplates,
                             ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.toolCallbacks = toolCallbacks;
        this.resourceTemplates = resourceTemplates;
        this.promptTemplates = promptTemplates;
    }

    public McpRequestHandler(List<ToolCallback> toolCallbacks,
                             Map<String, ResourceTemplate> resourceTemplates,
                             Map<String, PromptTemplate> promptTemplates) {
        this(toolCallbacks, resourceTemplates, promptTemplates, new ObjectMapper());
    }

    /**
     * Process a single JSON-RPC request string and return the JSON-RPC response string,
     * or {@code null} for notifications that require no response.
     */
    public String handleRequest(String json) throws Exception {
        if (json == null || json.isBlank()) {
            return objectMapper.writeValueAsString(errorResponse(null, -32700, "Parse error: empty request"));
        }
        final JsonNode request;
        try {
            request = objectMapper.readTree(json);
        } catch (Exception e) {
            org.slf4j.LoggerFactory.getLogger(McpRequestHandler.class).warn("[MCP] parse_error={}", e.getClass().getSimpleName());
            return objectMapper.writeValueAsString(errorResponse(null, -32700, "Parse error"));
        }
        ObjectNode response = handleRequest(request);
        if (response == null) {
            return null;
        }
        return objectMapper.writeValueAsString(response);
    }

    private ObjectNode handleRequest(JsonNode request) {
        if (request == null || request.isNull() || !request.isObject()) {
            JsonNode idNode = (request != null && request.isObject()) ? request.get("id") : null;
            return errorResponse(idNode, -32600, "Invalid Request");
        }
        JsonNode idNode = request.get("id");
        if (!request.has("method") || request.get("method") == null || request.get("method").isNull() || !request.get("method").isTextual()) {
            return errorResponse(idNode, -32600, "Invalid Request: missing method");
        }
        if (request.has("params") && request.get("params") != null && !request.get("params").isNull() && !request.get("params").isObject()) {
            return errorResponse(idNode, -32602, "Invalid params: expected object");
        }

        String method = request.get("method").asText();
        JsonNode params = request.get("params");

        if ("2.0".equals(method)) {
            // unlikely typo, treat as method name lookup will fail below; keep normal path
        }

        switch (method) {
            case METHOD_INITIALIZE:
                return handleInitialize(idNode);
            case METHOD_INITIALIZED:
                return null; // notification: no response
            case METHOD_TOOLS_LIST:
                return handleToolsList(idNode);
            case METHOD_TOOLS_CALL:
                return handleToolsCall(params, idNode);
            case METHOD_RESOURCES_LIST:
                return handleResourcesList(idNode);
            case METHOD_RESOURCES_READ:
                return handleResourcesRead(params, idNode);
            case METHOD_PROMPTS_LIST:
                return handlePromptsList(idNode);
            case METHOD_PROMPTS_GET:
                return handlePromptsGet(params, idNode);
            default:
                return errorResponse(idNode, -32601, "Method not found: " + method);
        }
    }

    private ObjectNode handleInitialize(JsonNode idNode) {
        ObjectNode result = objectMapper.createObjectNode();
        result.put("protocolVersion", getProtocolVersion());
        ObjectNode capabilities = objectMapper.createObjectNode();
        capabilities.putObject("logging");
        ObjectNode toolsCap = objectMapper.createObjectNode();
        toolsCap.put("listChanged", false);
        capabilities.set("tools", toolsCap);
        capabilities.set("resources", objectMapper.createObjectNode());
        capabilities.set("prompts", objectMapper.createObjectNode());
        ObjectNode rootsCap = objectMapper.createObjectNode();
        rootsCap.put("listChanged", false);
        capabilities.set("roots", rootsCap);
        capabilities.set("sampling", objectMapper.createObjectNode());
        capabilities.set("completion", objectMapper.createObjectNode());
        result.set("capabilities", capabilities);

        ObjectNode serverInfo = objectMapper.createObjectNode();
        serverInfo.put("name", "vaadin-backend-drift-inspector");
        serverInfo.put("version", "1.0.0");
        result.set("serverInfo", serverInfo);

        result.put("instructions", "Vaadin Backend Drift Inspector - Analyzes Spring Boot + Vaadin projects for drift, security, navigation, OpenAPI, ArchUnit, and cross-tier verification.");

        return successResponse(idNode, result);
    }

    private ObjectNode handleToolsList(JsonNode idNode) {
        ArrayNode tools = objectMapper.createArrayNode();
        for (ToolCallback callback : toolCallbacks) {
            ToolDefinition def = callback.getToolDefinition();
            ObjectNode tool = objectMapper.createObjectNode();
            tool.put("name", def.name());
            tool.put("description", def.description());
            JsonNode schemaNode = objectMapper.createObjectNode().put("type", "object");
            if (def.inputSchema() != null && !def.inputSchema().isBlank()) {
                try {
                    JsonNode parsed = objectMapper.readTree(def.inputSchema());
                    if (parsed != null && parsed.isObject()) {
                        schemaNode = parsed;
                    }
                } catch (Exception ignored) {
                    // fall back to empty object schema below
                }
            }
            if (schemaNode.isObject()) {
                ObjectNode schemaObj = (ObjectNode) schemaNode;
                if (!schemaObj.has("type")) {
                    schemaObj.put("type", "object");
                }
                if (!schemaObj.has("properties")) {
                    schemaObj.set("properties", objectMapper.createObjectNode());
                }
            }
            tool.set("inputSchema", schemaNode);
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
            ObjectNode result = objectMapper.createObjectNode();
            ArrayNode contentArray = objectMapper.createArrayNode();
            ObjectNode contentNode = objectMapper.createObjectNode();
            contentNode.put("type", "text");
            contentNode.put("text", resultJson);
            contentArray.add(contentNode);
            result.set("content", contentArray);
            result.put("isError", false);
            return successResponse(idNode, result);
        } catch (Exception e) {
            return errorResponse(idNode, -32603, "Internal error: " + e.getMessage());
        }
    }

    private ObjectNode handleResourcesList(JsonNode idNode) {
        ArrayNode resources = objectMapper.createArrayNode();
        for (Map.Entry<String, ResourceTemplate> entry : resourceTemplates.entrySet()) {
            ResourceTemplate tmpl = entry.getValue();
            ObjectNode resource = objectMapper.createObjectNode();
            resource.put("uri", tmpl.uriTemplate());
            resource.put("name", uriToName(tmpl.uriTemplate()));
            resource.put("description", tmpl.description());
            resource.put("mimeType", "text/plain");
            resources.add(resource);
        }
        ObjectNode result = objectMapper.createObjectNode();
        result.set("resources", resources);
        return successResponse(idNode, result);
    }

    private ObjectNode handleResourcesRead(JsonNode params, JsonNode idNode) {
        if (params == null || !params.has("uri") || params.get("uri") == null || params.get("uri").isNull() || !params.get("uri").isTextual()) {
            return errorResponse(idNode, -32602, "Invalid params: missing uri");
        }
        String uri = params.get("uri").asText();
        ResourceTemplate tmpl = findResourceTemplate(uri);
        if (tmpl == null) {
            return errorResponse(idNode, -32602, "Unknown resource URI: " + uri);
        }
        try {
            Map<String, Object> args = extractUriArgs(tmpl.uriTemplate(), uri);
            String content = tmpl.contentProvider().apply(args);
            ObjectNode result = objectMapper.createObjectNode();
            ArrayNode contents = objectMapper.createArrayNode();
            ObjectNode contentNode = objectMapper.createObjectNode();
            contentNode.put("type", "text");
            contentNode.put("uri", uri);
            contentNode.put("mimeType", "text/plain");
            contentNode.put("text", content);
            contents.add(contentNode);
            result.set("contents", contents);
            return successResponse(idNode, result);
        } catch (Exception e) {
            return errorResponse(idNode, -32603, "Resource read error: " + e.getMessage());
        }
    }

    private ObjectNode handlePromptsList(JsonNode idNode) {
        ArrayNode prompts = objectMapper.createArrayNode();
        for (PromptTemplate tmpl : promptTemplates.values()) {
            ObjectNode prompt = objectMapper.createObjectNode();
            prompt.put("name", tmpl.name());
            prompt.put("description", tmpl.description());
            ArrayNode argsArray = objectMapper.createArrayNode();
            for (PromptArgument arg : tmpl.arguments()) {
                ObjectNode argNode = objectMapper.createObjectNode();
                argNode.put("name", arg.name());
                argNode.put("description", arg.description());
                argNode.put("required", arg.required());
                argsArray.add(argNode);
            }
            prompt.set("arguments", argsArray);
            prompts.add(prompt);
        }
        ObjectNode result = objectMapper.createObjectNode();
        result.set("prompts", prompts);
        return successResponse(idNode, result);
    }

    private ObjectNode handlePromptsGet(JsonNode params, JsonNode idNode) {
        if (params == null || !params.has("name") || params.get("name") == null || params.get("name").isNull() || !params.get("name").isTextual()) {
            return errorResponse(idNode, -32602, "Invalid params: missing name");
        }
        String name = params.get("name").asText();
        PromptTemplate tmpl = promptTemplates.get(name);
        if (tmpl == null) {
            return errorResponse(idNode, -32602, "Unknown prompt: " + name);
        }
        JsonNode argumentsNode = params.get("arguments");
        Map<String, Object> args = argumentsNode != null && argumentsNode.isObject()
                ? objectMapper.convertValue(argumentsNode, Map.class)
                : Map.of();
        String body = substitute(tmpl.bodyTemplate(), args);
        ObjectNode result = objectMapper.createObjectNode();
        result.put("description", tmpl.description());
        ArrayNode messages = objectMapper.createArrayNode();
        ObjectNode message = objectMapper.createObjectNode();
        message.put("role", "user");
        ObjectNode content = objectMapper.createObjectNode();
        content.put("type", "text");
        content.put("text", body);
        message.set("content", content);
        messages.add(message);
        result.set("messages", messages);
        return successResponse(idNode, result);
    }

    /* --------------------------------------------------------------- */
    /* URI template matching helpers                                   */
    /* --------------------------------------------------------------- */

    private ResourceTemplate findResourceTemplate(String uri) {
        for (Map.Entry<String, ResourceTemplate> entry : resourceTemplates.entrySet()) {
            if (uriMatches(entry.getKey(), uri)) {
                return entry.getValue();
            }
        }
        return null;
    }

    private boolean uriMatches(String template, String uri) {
        String[] tParts = template.split("\\{")[0].split("/");
        String[] uParts = uri.split("/");
        if (tParts.length != uParts.length) {
            return false;
        }
        for (int i = 0; i < tParts.length; i++) {
            if (!tParts[i].equals(uParts[i])) {
                return false;
            }
        }
        return true;
    }

    private Map<String, Object> extractUriArgs(String template, String uri) {
        Map<String, Object> args = new LinkedHashMap<>();
        int braceStart = template.indexOf('{');
        while (braceStart >= 0) {
            int braceEnd = template.indexOf('}', braceStart);
            if (braceEnd < 0) break;
            String paramName = template.substring(braceStart + 1, braceEnd);
            String prefix = template.substring(0, braceStart);
            int prefixSegments = prefix.isEmpty() ? 0 : prefix.split("/").length;
            String[] uParts = uri.split("/");
            if (prefixSegments < uParts.length) {
                args.put(paramName, uParts[prefixSegments]);
            }
            braceStart = template.indexOf('{', braceEnd);
        }
        return args;
    }

    private String uriToName(String uriTemplate) {
        String last = uriTemplate.substring(uriTemplate.lastIndexOf('/') + 1);
        return last.replace("{", "").replace("}", "");
    }

    private String substitute(String template, Map<String, Object> args) {
        String result = template;
        for (Map.Entry<String, Object> entry : args.entrySet()) {
            result = result.replace("{" + entry.getKey() + "}",
                    String.valueOf(entry.getValue()));
        }
        return result;
    }

    public int getToolCount() {
        return toolCallbacks == null ? 0 : toolCallbacks.size();
    }

    public String getProtocolVersion() {
        return "2024-11-05";
    }

    /* --------------------------------------------------------------- */
    /* Response helpers                                                */
    /* --------------------------------------------------------------- */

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
