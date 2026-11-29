package com.backendmcp.mcp.http;

import com.backendmcp.mcp.McpRequestHandler;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Streamable HTTP + SSE MCP endpoint.
 * <p>
 * Accepts JSON-RPC POST requests at {@code /mcp} and returns JSON-RPC responses.
 * Supports {@code text/event-stream} for server-sent events (logging, progress).
 * <p>
 * This mirrors the remote-capable transport used by Google Workspace MCP and GitHub MCP,
 * where the server is reachable over HTTP rather than only via local stdio.
 */
@RestController
@RequestMapping("/mcp")
public class McpHttpController {

    private final McpRequestHandler handler;
    private final List<SseEmitter> emitters = new CopyOnWriteArrayList<>();

    public McpHttpController(McpRequestHandler handler) {
        this.handler = handler;
    }

    /**
     * Handle a JSON-RPC request over HTTP.
     * Content-Type: application/json
     * Accept: application/json, text/event-stream
     */
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE,
                 produces = {MediaType.APPLICATION_JSON_VALUE, MediaType.TEXT_EVENT_STREAM_VALUE})
    public ResponseEntity<Object> handle(@RequestBody(required = false) String json,
                                         @org.springframework.web.bind.annotation.RequestHeader(value = "MCP-Session-Id", required = false) String sessionId) throws Exception {
        if (json == null || json.isBlank()) {
            return ResponseEntity.badRequest().contentType(MediaType.APPLICATION_JSON).body(parseError("Empty request body"));
        }
        String response = handler.handleRequest(json);
        if (response == null) {
            ResponseEntity.HeadersBuilder<?> nb = ResponseEntity.noContent();
            if (sessionId != null && !sessionId.isBlank()) nb.header("MCP-Session-Id", sessionId);
            return nb.build();
        }
        ResponseEntity.BodyBuilder b = ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON);
        if (sessionId != null && !sessionId.isBlank()) b.header("MCP-Session-Id", sessionId);
        return b.body(response);
    }

    private String parseError(String message) {
        return "{\"jsonrpc\":\"2.0\",\"error\":{\"code\":-32700,\"message\":\"" + message + "\"},\"id\":null}";
    }

    /**
     * SSE endpoint for server-to-client messages (logging, progress notifications).
     * Clients connect with a GET request and receive events as text/event-stream.
     */
    @org.springframework.web.bind.annotation.GetMapping(
            value = "/sse",
            produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter sse() {
        SseEmitter emitter = new SseEmitter(0L);
        emitters.add(emitter);
        emitter.onCompletion(() -> emitters.remove(emitter));
        emitter.onTimeout(() -> emitters.remove(emitter));
        emitter.onError((ex) -> emitters.remove(emitter));
        return emitter;
    }

    /**
     * Broadcast a message to all connected SSE clients. Used for logging and progress
     * notifications from long-running tools.
     */
    void broadcast(String event, String data) {
        String message = "event: " + event + "\ndata: " + data + "\n\n";
        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event().data(message));
            } catch (IOException ignored) {
                emitters.remove(emitter);
            }
        }
    }
}
