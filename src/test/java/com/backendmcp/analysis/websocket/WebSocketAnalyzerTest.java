package com.backendmcp.analysis.websocket;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class WebSocketAnalyzerTest {

    @Test
    void analyzeEndpointsWithoutConfigOrSecurity(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("ChatEndpoint.java"), """
                package com.example;
                import org.springframework.messaging.handler.annotation.MessageMapping;
                public class ChatEndpoint {
                    @MessageMapping("/chat")
                    public void chat(String msg) {}
                }
                """);

        WebSocketAnalyzer analyzer = new WebSocketAnalyzer();
        WebSocketAnalyzer.WebSocketAnalysisResult result = analyzer.analyze(root);

        assertNotNull(result);
        assertTrue(result.websocketEndpointCount() >= 1);
        assertFalse(result.hasWebSocketConfig());
        assertTrue(result.endpointsWithoutAuthCount() >= 1);
        assertNotNull(result.toSummary());
        assertTrue(result.totalFindings() >= 0);
    }

    @Test
    void analyzeConfiguredWebSocket(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("WsConfig.java"), """
                package com.example;
                import org.springframework.context.annotation.Configuration;
                import org.springframework.web.socket.config.annotation.*;
                @Configuration
                @EnableWebSocketMessageBroker
                public class WsConfig implements WebSocketMessageBrokerConfigurer {
                    public void configureMessageBroker(Object r) {}
                    public void registerStompEndpoints(Object r) {
                        // setAllowedOrigins
                        String a = "setAllowedOrigins";
                    }
                    public void configureWebSocketTransport(Object r) {
                        String s = "maxTextMessageSize";
                        String h = "heartbeatInterval";
                    }
                }
                """);
        Files.writeString(src.resolve("ChatEndpoint.java"), """
                package com.example;
                import org.springframework.messaging.handler.annotation.MessageMapping;
                import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
                import java.security.Principal;
                public class ChatEndpoint {
                    @MessageMapping("/chat")
                    public void chat(String msg, Principal principal) {}
                    @MessageExceptionHandler
                    public void err(Exception e){}
                }
                """);

        WebSocketAnalyzer analyzer = new WebSocketAnalyzer();
        WebSocketAnalyzer.WebSocketAnalysisResult result = analyzer.analyze(root);

        assertNotNull(result);
        assertTrue(result.hasWebSocketConfig());
        assertTrue(result.hasEnableWebSocket());
        assertTrue(result.hasAuthentication());
        assertTrue(result.hasMessageSizeLimit());
        assertTrue(result.hasConnectTimeout());
        assertTrue(result.hasAllowedOrigins());
        assertTrue(result.hasErrorHandler());
        assertTrue(result.websocketConfigClassCount() >= 1);
        assertNotNull(result.toSummary());
    }
}
