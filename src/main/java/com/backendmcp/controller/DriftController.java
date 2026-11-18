package com.backendmcp.controller;

import com.backendmcp.mcp.McpRequestHandler;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * Drift analysis REST endpoint for the Vaadin Backend Drift Inspector MCP server.
 * <p>
 * Accepts JSON-RPC POST requests to trigger drift analysis between Spring Boot
 * backend and Vaadin frontend. Mirrors {@link com.backendmcp.mcp.http.McpHttpController}
 * but exposes a dedicated {@code /drift} path for drift-specific operations.
 */
@RestController
@RequestMapping("/drift")
public class DriftController {

    private final McpRequestHandler handler;

    public DriftController(List<ToolCallback> toolCallbacks,
                           Map<String, com.backendmcp.mcp.resources.ResourcesConfig.ResourceTemplate> resourceTemplates,
                           Map<String, com.backendmcp.mcp.prompts.PromptsConfig.PromptTemplate> promptTemplates) {
        this.handler = new McpRequestHandler(toolCallbacks, resourceTemplates, promptTemplates);
    }

    /**
     * Trigger drift analysis between a backend and Vaadin project.
     * Expects a JSON body with {@code backendRoot} and {@code vaadinRoot} paths.
     */
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE,
                 produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> analyzeDrift(@RequestBody Map<String, String> request) {
        String backendRoot = request.get("backendRoot");
        String vaadinRoot = request.get("vaadinRoot");

        if (backendRoot == null || vaadinRoot == null) {
            return ResponseEntity.badRequest()
                .body(Map.of("error", "backendRoot and vaadinRoot are required"));
        }

        try {
            String result = handler.handleRequest(
                "{\"jsonrpc\":\"2.0\",\"id\":\"drift-1\",\"method\":\"analyze_drift\"," +
                "\"params\":{\"backendRoot\":\"" + backendRoot + "\",\"vaadinRoot\":\"" + vaadinRoot + "\"}}"
            );
            return ResponseEntity.ok(Map.of("result", result));
        } catch (Exception e) {
            return ResponseEntity.internalServerError()
                .body(Map.of("error", e.getMessage()));
        }
    }
}
