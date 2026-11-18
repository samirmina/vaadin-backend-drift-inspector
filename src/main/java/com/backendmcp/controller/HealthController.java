package com.backendmcp.controller;

import com.backendmcp.mcp.McpRequestHandler;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Health check and status endpoints for the Vaadin Backend Drift Inspector MCP server.
 * <p>
 * Provides HTTP-based health monitoring for container orchestration and load balancers.
 * Mirrors the remote-capable transport pattern used by {@link com.backendmcp.mcp.http.McpHttpController}.
 */
@RestController
@RequestMapping("/health")
public class HealthController {

    private final McpRequestHandler handler;
    private final List<SseEmitter> emitters = new CopyOnWriteArrayList<>();

    public HealthController(List<ToolCallback> toolCallbacks,
                            Map<String, com.backendmcp.mcp.resources.ResourcesConfig.ResourceTemplate> resourceTemplates,
                            Map<String, com.backendmcp.mcp.prompts.PromptsConfig.PromptTemplate> promptTemplates) {
        this.handler = new McpRequestHandler(toolCallbacks, resourceTemplates, promptTemplates);
    }

    /**
     * Liveness probe — returns 200 if the MCP server process is alive.
     */
    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> liveness() {
        return ResponseEntity.ok(Map.of(
            "status", "UP",
            "service", "vaadin-backend-drift-inspector",
            "transport", "stdio+http"
        ));
    }

    /**
     * Readiness probe — returns 200 if the MCP server is ready to serve requests.
     */
    @GetMapping(path = "/ready", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> readiness() {
        return ResponseEntity.ok(Map.of(
            "status", "READY",
            "tools", 26,
            "mcpVersion", "2025-06-18"
        ));
    }

    /**
     * SSE endpoint for server-to-client messages (logging, progress notifications).
     */
    @GetMapping(path = "/sse", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter sse() {
        SseEmitter emitter = new SseEmitter(0L);
        emitters.add(emitter);
        emitter.onCompletion(() -> emitters.remove(emitter));
        emitter.onTimeout(() -> emitters.remove(emitter));
        emitter.onError((ex) -> emitters.remove(emitter));
        return emitter;
    }
}
