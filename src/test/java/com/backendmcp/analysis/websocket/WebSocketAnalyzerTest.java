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

    @Test
    void emptyProjectNoFindings(@TempDir Path root) {
        WebSocketAnalyzer.WebSocketAnalysisResult r = new WebSocketAnalyzer().analyze(root);
        assertEquals(0, r.websocketEndpointCount());
        assertEquals(0, r.websocketConfigClassCount());
        assertEquals(0, r.endpointsWithoutAuthCount());
        assertFalse(r.hasWebSocketConfig());
        assertFalse(r.hasEnableWebSocket());
        assertFalse(r.hasAuthentication());
        assertFalse(r.hasMessageSizeLimit());
        assertFalse(r.hasConnectTimeout());
        assertFalse(r.hasAllowedOrigins());
        assertFalse(r.hasErrorHandler());
        assertEquals(0, r.totalFindings());
        assertFalse(r.hasCritical());
        assertFalse(r.hasHigh());
        assertTrue(r.toSummary().contains("WebSocket"));
    }

    @Test
    void ignoresNonJavaAndDirectories(@TempDir Path root) throws Exception {
        Files.createDirectories(root.resolve("src/Fake.java"));
        Files.writeString(root.resolve("src/readme.txt"), "@MessageMapping @EnableWebSocket Principal maxMessageSize heartbeat setAllowedOrigins @MessageExceptionHandler");
        Files.writeString(root.resolve("src/script.js"), "@MessageMapping class X{}");
        WebSocketAnalyzer.WebSocketAnalysisResult r = new WebSocketAnalyzer().analyze(root);
        assertEquals(0, r.websocketEndpointCount());
        assertEquals(0, r.totalFindings());
    }

    @Test
    void missingConfigBoundary(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("E.java"), "class E { @MessageMapping(\"/x\") void x(Principal p){} @MessageExceptionHandler void e(){} }");
        WebSocketAnalyzer.WebSocketAnalysisResult r = new WebSocketAnalyzer().analyze(root);
        assertEquals(1, r.websocketEndpointCount());
        assertFalse(r.hasWebSocketConfig());
        assertTrue(r.findings().stream().anyMatch(f -> "MISSING_WEBSOCKET_CONFIG".equals(f.ruleId())));

        Path src2 = root.resolve("src2");
        Files.createDirectories(src2);
        Files.writeString(src2.resolve("E.java"), "class E { @MessageMapping(\"/x\") void x(Principal p){} @MessageExceptionHandler void e(){} }");
        Files.writeString(src2.resolve("C.java"), "@EnableWebSocketMessageBroker class C implements WebSocketMessageBrokerConfigurer {}");
        WebSocketAnalyzer.WebSocketAnalysisResult r2 = new WebSocketAnalyzer().analyze(src2);
        assertTrue(r2.hasWebSocketConfig());
        assertTrue(r2.hasEnableWebSocket());
        assertTrue(r2.findings().stream().noneMatch(f -> "MISSING_WEBSOCKET_CONFIG".equals(f.ruleId())));
    }

    @Test
    void authMessageSizeTimeoutOriginsErrorBoundaries(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("E.java"), "class E { @MessageMapping(\"/x\") void x(String m){} }");
        WebSocketAnalyzer.WebSocketAnalysisResult r = new WebSocketAnalyzer().analyze(root);
        assertEquals(1, r.endpointsWithoutAuthCount());
        assertTrue(r.findings().stream().anyMatch(f -> "WEBSOCKET_WITHOUT_AUTHENTICATION".equals(f.ruleId()) && "High".equals(f.severity())));
        assertTrue(r.findings().stream().anyMatch(f -> "MISSING_MESSAGE_SIZE_LIMIT".equals(f.ruleId())));
        assertTrue(r.findings().stream().anyMatch(f -> "MISSING_CONNECT_TIMEOUT".equals(f.ruleId())));
        assertTrue(r.findings().stream().anyMatch(f -> "MISSING_ALLOWED_ORIGINS".equals(f.ruleId())));
        assertTrue(r.findings().stream().anyMatch(f -> "MISSING_ERROR_HANDLER".equals(f.ruleId())));

        Path src2 = root.resolve("src2");
        Files.createDirectories(src2);
        Files.writeString(src2.resolve("E.java"), "class E { @MessageMapping(\"/x\") void x(Principal p){} @MessageExceptionHandler void e(){} }");
        Files.writeString(src2.resolve("C.java"), "class C { void x(){ String a=\"maxTextMessageSize\"; String b=\"heartbeat\"; String c=\"setAllowedOrigins\"; } }");
        WebSocketAnalyzer.WebSocketAnalysisResult r2 = new WebSocketAnalyzer().analyze(src2);
        assertEquals(0, r2.endpointsWithoutAuthCount());
        assertTrue(r2.hasAuthentication());
        assertTrue(r2.hasMessageSizeLimit());
        assertTrue(r2.hasConnectTimeout());
        assertTrue(r2.hasAllowedOrigins());
        assertTrue(r2.hasErrorHandler());
        assertTrue(r2.findings().stream().noneMatch(f -> "WEBSOCKET_WITHOUT_AUTHENTICATION".equals(f.ruleId())));
        assertTrue(r2.findings().stream().noneMatch(f -> "MISSING_MESSAGE_SIZE_LIMIT".equals(f.ruleId())));
        assertTrue(r2.findings().stream().noneMatch(f -> "MISSING_CONNECT_TIMEOUT".equals(f.ruleId())));
        assertTrue(r2.findings().stream().noneMatch(f -> "MISSING_ALLOWED_ORIGINS".equals(f.ruleId())));
        assertTrue(r2.findings().stream().noneMatch(f -> "MISSING_ERROR_HANDLER".equals(f.ruleId())));
    }

    @Test
    void ignoresNonRelevant(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("readme.txt"), "@EnableWebSocketMessageBroker");
        WebSocketAnalyzer.WebSocketAnalysisResult r = new WebSocketAnalyzer().analyze(root);
        assertNotNull(r.findings());
    }
    @Test
    void detectsWebSocketConfig(@TempDir Path root) throws Exception {
        Path src=root.resolve("src"); Files.createDirectories(src);
        Files.writeString(src.resolve("W.java"), "import org.springframework.context.annotation.Configuration; import org.springframework.web.socket.config.annotation.*; @Configuration @EnableWebSocketMessageBroker class W implements WebSocketMessageBrokerConfigurer {}");
        WebSocketAnalyzer.WebSocketAnalysisResult r = new WebSocketAnalyzer().analyze(root);
        assertTrue(r.hasWebSocketConfig());
    }
    @Test
    void nonWebSocketJavaIgnored(@TempDir Path root) throws Exception {
        Path src=root.resolve("src"); Files.createDirectories(src);
        Files.writeString(src.resolve("A.java"), "class A {}");
        WebSocketAnalyzer.WebSocketAnalysisResult r = new WebSocketAnalyzer().analyze(root);
        assertFalse(r.hasWebSocketConfig());
    }
    @Test
    void findingAndResultAccessors() {
        WebSocketAnalyzer.WebSocketFinding f = new WebSocketAnalyzer.WebSocketFinding("R","High","fp","d","rec");
        assertEquals("R", f.ruleId());
        assertEquals("High", f.severity());
        assertEquals("fp", f.filePath());
        assertEquals("d", f.description());
        assertEquals("rec", f.recommendation());
        WebSocketAnalyzer.WebSocketAnalysisResult r = new WebSocketAnalyzer.WebSocketAnalysisResult(
                java.util.List.of(f),1,2,3,true,true,true,true,true,true,true);
        assertEquals(1, r.totalFindings());
        assertEquals(1, r.highCount());
        assertEquals(1, r.websocketEndpointCount());
        assertEquals(2, r.websocketConfigClassCount());
        assertEquals(3, r.endpointsWithoutAuthCount());
        assertTrue(r.hasWebSocketConfig());
        assertTrue(r.hasEnableWebSocket());
        assertTrue(r.hasAuthentication());
        assertTrue(r.hasMessageSizeLimit());
        assertTrue(r.hasConnectTimeout());
        assertTrue(r.hasAllowedOrigins());
        assertTrue(r.hasErrorHandler());
        assertTrue(r.hasHigh());
        assertFalse(r.hasCritical());
        assertTrue(r.toSummary().contains("R"));
    }

    @Test
    void findingAndResultAccessorsFull() {
        WebSocketAnalyzer.WebSocketFinding crit = new WebSocketAnalyzer.WebSocketFinding("C","Critical","fp","d","rec");
        WebSocketAnalyzer.WebSocketFinding med = new WebSocketAnalyzer.WebSocketFinding("M","Medium","fp","d","rec");
        WebSocketAnalyzer.WebSocketFinding low = new WebSocketAnalyzer.WebSocketFinding("L","Low","fp","d","rec");
        WebSocketAnalyzer.WebSocketAnalysisResult r = new WebSocketAnalyzer.WebSocketAnalysisResult(
                java.util.List.of(crit, med, low), 1,2,3,true,true,true,true,true,true,true);
        assertEquals(3, r.totalFindings());
        assertEquals(1, r.criticalCount());
        assertEquals(0, r.highCount());
        assertEquals(1, r.mediumCount());
        assertEquals(1, r.lowCount());
        assertTrue(r.hasCritical());
        assertFalse(r.hasHigh());
        String s = r.toSummary();
        assertTrue(s.contains("  Critical: 1"));
        assertTrue(s.contains("  Medium: 1"));
        assertTrue(s.contains("  Low: 1"));
        WebSocketAnalyzer.WebSocketAnalysisResult empty = new WebSocketAnalyzer.WebSocketAnalysisResult(
                java.util.List.of(), 0,0,0,false,false,false,false,false,false,false);
        assertFalse(empty.hasCritical());
        assertFalse(empty.hasHigh());
    }

}
