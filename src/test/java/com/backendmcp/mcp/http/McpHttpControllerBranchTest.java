package com.backendmcp.mcp.http;

import com.backendmcp.mcp.McpRequestHandler;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class McpHttpControllerBranchTest {

    @Test
    void sseRegistersEmitterAndBroadcastCleansUpOnFailure() throws Exception {
        McpHttpController c = new McpHttpController(new McpRequestHandler(List.of(), Map.of(), Map.of()));
        SseEmitter emitter = c.sse();
        assertNotNull(emitter);

        Field f = McpHttpController.class.getDeclaredField("emitters");
        f.setAccessible(true);
        @SuppressWarnings("unchecked")
        List<SseEmitter> emitters = (List<SseEmitter>) f.get(c);
        assertTrue(emitters.contains(emitter));

        SseEmitter failing = new SseEmitter() {
            @Override
            public void send(SseEventBuilder builder) throws IOException {
                throw new IOException("boom");
            }
        };
        emitters.clear();
        emitters.add(failing);

        c.broadcast("log", "{\"x\":1}");
        assertTrue(emitters.isEmpty(), "failing emitter should be removed");
    }
}
