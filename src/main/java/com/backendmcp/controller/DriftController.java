package com.backendmcp.controller;

import com.backendmcp.mcp.McpRequestHandler;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Drift analysis REST endpoint for the Vaadin Backend Drift Inspector MCP server.
 * <p>
 * Accepts requests to trigger drift analysis between a Spring Boot backend and
 * a Vaadin frontend and delegates to {@link McpRequestHandler} as a JSON-RPC
 * tool call.
 */
@RestController
@RequestMapping("/drift")
public class DriftController {

    private final McpRequestHandler handler;
    private final ObjectMapper objectMapper;

    public DriftController(McpRequestHandler handler, ObjectMapper objectMapper) {
        this.handler = handler;
        this.objectMapper = objectMapper;
    }

    /**
     * Trigger drift analysis between a backend and Vaadin project.
     * Expects a JSON body with {@code backendRoot} and {@code vaadinRoot} paths.
     */
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE,
                 produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Object> analyzeDrift(@RequestBody Map<String, String> request) {
        String backendRoot = request == null ? null : request.get("backendRoot");
        String vaadinRoot = request == null ? null : request.get("vaadinRoot");

        if (backendRoot == null || backendRoot.isBlank() || vaadinRoot == null || vaadinRoot.isBlank()) {
            return ResponseEntity.badRequest()
                .body(Map.of("error", "backendRoot and vaadinRoot are required"));
        }

        try {
            ObjectNode rpc = objectMapper.createObjectNode();
            rpc.put("jsonrpc", "2.0");
            rpc.put("id", "drift-1");
            rpc.put("method", "analyze_drift");
            ObjectNode params = rpc.putObject("params");
            params.put("backendRoot", backendRoot);
            params.put("vaadinRoot", vaadinRoot);

            String result = handler.handleRequest(objectMapper.writeValueAsString(rpc));
            if (result == null) {
                return ResponseEntity.noContent().build();
            }
            JsonNode resultNode = objectMapper.readTree(result);
            return ResponseEntity.ok(resultNode);
        } catch (Exception e) {
            String message = e.getMessage() == null ? "internal error" : e.getMessage();
            return ResponseEntity.internalServerError()
                .body(Map.of("error", message));
        }
    }
}
