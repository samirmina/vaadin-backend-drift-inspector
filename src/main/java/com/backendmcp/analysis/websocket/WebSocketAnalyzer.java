package com.backendmcp.analysis.websocket;

import com.backendmcp.platform.TargetProject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Analyzes WebSocket configuration in a Spring Boot backend.
 * <p>
 * Detects:
 * <ul>
 *   <li>Missing WebSocket configuration</li>
 *   <li>WebSocket endpoints without authentication</li>
 *   <li>Missing message size limits</li>
 *   <li>Missing connection timeout configuration</li>
 *   <li>Missing allowed origins for WebSocket</li>
 *   <li>WebSocket without error handling</li>
 * </ul>
 * <p>
 * All detection is static source analysis.
 */
public class WebSocketAnalyzer {

    private static final Pattern WEBSOCKET_PATTERN =
        Pattern.compile("@ServerEndpoint|@MessageMapping|@SubscribeMapping");
    private static final Pattern WEBSOCKET_CONFIG_PATTERN =
        Pattern.compile("AbstractWebSocketMessageBrokerConfigurer|WebSocketMessageBrokerConfigurer");
    private static final Pattern ENABLE_WEBSOCKET_PATTERN =
        Pattern.compile("@EnableWebSocket|@EnableWebSocketMessageBroker");
    private static final Pattern AUTHENTICATION_PATTERN =
        Pattern.compile("Principal|authentication|@AuthenticationPrincipal");
    private static final Pattern MESSAGE_SIZE_PATTERN =
        Pattern.compile("maxMessageSize|messageSize|maxTextMessageSize|maxBinaryMessageSize");
    private static final Pattern CONNECT_TIMEOUT_PATTERN =
        Pattern.compile("connectTimeout|heartbeat|heartbeatInterval");
    private static final Pattern ALLOWED_ORIGINS_WS_PATTERN =
        Pattern.compile("setAllowedOrigins|allowedOrigins");
    private static final Pattern ERROR_HANDLER_PATTERN =
        Pattern.compile("@MessageExceptionHandler|handleTransportError");

        public WebSocketAnalysisResult analyze(Path backendRoot) {
        return analyze(backendRoot, null);
    }

    public WebSocketAnalysisResult analyze(Path backendRoot, com.backendmcp.config.DriftInspectorConfig config) {

        List<WebSocketFinding> findings = new ArrayList<>();
        List<String> websocketEndpointClasses = new ArrayList<>();
        List<String> websocketConfigClasses = new ArrayList<>();
        List<String> endpointsWithoutAuth = new ArrayList<>();
        AtomicBoolean hasWebSocketConfig = new AtomicBoolean(false);
        AtomicBoolean hasEnableWebSocket = new AtomicBoolean(false);
        AtomicBoolean hasAuthentication = new AtomicBoolean(false);
        AtomicBoolean hasMessageSizeLimit = new AtomicBoolean(false);
        AtomicBoolean hasConnectTimeout = new AtomicBoolean(false);
        AtomicBoolean hasAllowedOrigins = new AtomicBoolean(false);
        AtomicBoolean hasErrorHandler = new AtomicBoolean(false);

        try {
            Files.walk(backendRoot)
                .filter(Files::isRegularFile)
                .filter(p -> p.toString().endsWith(".java"))
                .forEach(file -> {
                    try {
                        List<String> lines = Files.readAllLines(file);
                        String content = String.join("\n", lines);
                        String filePath = file.toString();

                        // Detect WebSocket endpoints
                        if (WEBSOCKET_PATTERN.matcher(content).find()) {
                            websocketEndpointClasses.add(filePath);

                            // Check for authentication in endpoint
                            if (!AUTHENTICATION_PATTERN.matcher(content).find()) {
                                endpointsWithoutAuth.add(filePath);
                            }
                        }

                        // Detect WebSocket config classes
                            if (WEBSOCKET_CONFIG_PATTERN.matcher(content).find()) {
                                websocketConfigClasses.add(filePath);
                                hasWebSocketConfig.set(true);
                            }

                            // Detect @EnableWebSocket
                            if (ENABLE_WEBSOCKET_PATTERN.matcher(content).find()) {
                                hasEnableWebSocket.set(true);
                                hasWebSocketConfig.set(true);
                            }

                        // Check for authentication usage
                        if (AUTHENTICATION_PATTERN.matcher(content).find()) {
                            hasAuthentication.set(true);
                        }

                        // Check for message size limits
                        if (MESSAGE_SIZE_PATTERN.matcher(content).find()) {
                            hasMessageSizeLimit.set(true);
                        }

                        // Check for connection timeout
                        if (CONNECT_TIMEOUT_PATTERN.matcher(content).find()) {
                            hasConnectTimeout.set(true);
                        }

                        // Check for allowed origins
                        if (ALLOWED_ORIGINS_WS_PATTERN.matcher(content).find()) {
                            hasAllowedOrigins.set(true);
                        }

                        // Check for error handler
                        if (ERROR_HANDLER_PATTERN.matcher(content).find()) {
                            hasErrorHandler.set(true);
                        }
                    } catch (IOException e) {
                        // Skip unreadable files
                    }
                });
        } catch (IOException e) {
            throw new RuntimeException("Failed to walk backend directory: " + backendRoot, e);
        }

        // Check for missing WebSocket config
        if (!websocketEndpointClasses.isEmpty() && !hasWebSocketConfig.get()) {
            findings.add(new WebSocketFinding(
                "MISSING_WEBSOCKET_CONFIG",
                "Medium",
                backendRoot.toString(),
                "WebSocket endpoints exist but no WebSocket configuration found",
                "Add @EnableWebSocketMessageBroker and WebSocketMessageBrokerConfigurer"
            ));
        }

        // Check for endpoints without authentication
        if (!endpointsWithoutAuth.isEmpty()) {
            findings.add(new WebSocketFinding(
                "WEBSOCKET_WITHOUT_AUTHENTICATION",
                "High",
                backendRoot.toString(),
                endpointsWithoutAuth.size() + " WebSocket endpoint(s) without authentication",
                "Add Principal parameter or @AuthenticationPrincipal to WebSocket endpoints"
            ));
        }

        // Check for missing message size limit
        if (!websocketEndpointClasses.isEmpty() && !hasMessageSizeLimit.get()) {
            findings.add(new WebSocketFinding(
                "MISSING_MESSAGE_SIZE_LIMIT",
                "Low",
                backendRoot.toString(),
                "No WebSocket message size limit configured",
                "Set maxTextMessageSize or maxBinaryMessageSize to prevent large message attacks"
            ));
        }

        // Check for missing connection timeout
        if (!websocketEndpointClasses.isEmpty() && !hasConnectTimeout.get()) {
            findings.add(new WebSocketFinding(
                "MISSING_CONNECT_TIMEOUT",
                "Low",
                backendRoot.toString(),
                "No WebSocket connection timeout configured",
                "Set heartbeat or connect timeout to detect dead connections"
            ));
        }

        // Check for missing allowed origins
        if (!websocketEndpointClasses.isEmpty() && !hasAllowedOrigins.get()) {
            findings.add(new WebSocketFinding(
                "MISSING_ALLOWED_ORIGINS",
                "Medium",
                backendRoot.toString(),
                "No WebSocket allowed origins configured",
                "Set setAllowedOrigins to restrict cross-origin WebSocket connections"
            ));
        }

        // Check for missing error handler
        if (!websocketEndpointClasses.isEmpty() && !hasErrorHandler.get()) {
            findings.add(new WebSocketFinding(
                "MISSING_ERROR_HANDLER",
                "Low",
                backendRoot.toString(),
                "No WebSocket error handler configured",
                "Add @MessageExceptionHandler for error handling"
            ));
        }

                List<WebSocketFinding> filteredFindings = com.backendmcp.model.FindingFilter.filter(
                findings, f -> f.severity(), f -> null, f -> f.ruleId(), config);
return new WebSocketAnalysisResult(
            filteredFindings,
            websocketEndpointClasses.size(),
            websocketConfigClasses.size(),
            endpointsWithoutAuth.size(),
            hasWebSocketConfig.get(),
            hasEnableWebSocket.get(),
            hasAuthentication.get(),
            hasMessageSizeLimit.get(),
            hasConnectTimeout.get(),
            hasAllowedOrigins.get(),
            hasErrorHandler.get()
        );
    }

    public static class WebSocketFinding {
        private final String ruleId;
        private final String severity;
        private final String filePath;
        private final String description;
        private final String recommendation;

        public WebSocketFinding(String ruleId, String severity, String filePath,
                                String description, String recommendation) {
            this.ruleId = ruleId;
            this.severity = severity;
            this.filePath = filePath;
            this.description = description;
            this.recommendation = recommendation;
        }

        public String ruleId() { return ruleId; }
        public String severity() { return severity; }
        public String filePath() { return filePath; }
        public String description() { return description; }
        public String recommendation() { return recommendation; }
    }

    public static class WebSocketAnalysisResult {
        private final List<WebSocketFinding> findings;
        private final int websocketEndpointCount;
        private final int websocketConfigClassCount;
        private final int endpointsWithoutAuthCount;
        private final boolean hasWebSocketConfig;
        private final boolean hasEnableWebSocket;
        private final boolean hasAuthentication;
        private final boolean hasMessageSizeLimit;
        private final boolean hasConnectTimeout;
        private final boolean hasAllowedOrigins;
        private final boolean hasErrorHandler;
        private final String schemaVersion;

                public WebSocketAnalysisResult(List<WebSocketFinding> findings,
                                       int websocketEndpointCount,
                                       int websocketConfigClassCount,
                                       int endpointsWithoutAuthCount,
                                       boolean hasWebSocketConfig,
                                       boolean hasEnableWebSocket,
                                       boolean hasAuthentication,
                                       boolean hasMessageSizeLimit,
                                       boolean hasConnectTimeout,
                                       boolean hasAllowedOrigins,
                                       boolean hasErrorHandler) {
            this(findings, websocketEndpointCount, websocketConfigClassCount, endpointsWithoutAuthCount, hasWebSocketConfig, hasEnableWebSocket, hasAuthentication, hasMessageSizeLimit, hasConnectTimeout, hasAllowedOrigins, hasErrorHandler, "2.0");
        }

        public WebSocketAnalysisResult(List<WebSocketFinding> findings,
                                       int websocketEndpointCount,
                                       int websocketConfigClassCount,
                                       int endpointsWithoutAuthCount,
                                       boolean hasWebSocketConfig,
                                       boolean hasEnableWebSocket,
                                       boolean hasAuthentication,
                                       boolean hasMessageSizeLimit,
                                       boolean hasConnectTimeout,
                                       boolean hasAllowedOrigins,
                                       boolean hasErrorHandler, String schemaVersion) {
            this.findings = findings;
            this.websocketEndpointCount = websocketEndpointCount;
            this.websocketConfigClassCount = websocketConfigClassCount;
            this.endpointsWithoutAuthCount = endpointsWithoutAuthCount;
            this.hasWebSocketConfig = hasWebSocketConfig;
            this.hasEnableWebSocket = hasEnableWebSocket;
            this.hasAuthentication = hasAuthentication;
            this.hasMessageSizeLimit = hasMessageSizeLimit;
            this.hasConnectTimeout = hasConnectTimeout;
            this.hasAllowedOrigins = hasAllowedOrigins;
            this.hasErrorHandler = hasErrorHandler;
            this.schemaVersion = (schemaVersion == null || schemaVersion.isBlank()) ? "2.0" : schemaVersion;
        }

        public List<WebSocketFinding> findings() { return findings; }
        public int totalFindings() { return findings.size(); }
        public int criticalCount() {
            return (int) findings.stream().filter(f -> "Critical".equals(f.severity())).count();
        }
        public int highCount() {
            return (int) findings.stream().filter(f -> "High".equals(f.severity())).count();
        }
        public int mediumCount() {
            return (int) findings.stream().filter(f -> "Medium".equals(f.severity())).count();
        }
        public int lowCount() {
            return (int) findings.stream().filter(f -> "Low".equals(f.severity())).count();
        }
        public int websocketEndpointCount() { return websocketEndpointCount; }
        public int websocketConfigClassCount() { return websocketConfigClassCount; }
        public int endpointsWithoutAuthCount() { return endpointsWithoutAuthCount; }
        public boolean hasWebSocketConfig() { return hasWebSocketConfig; }
        public boolean hasEnableWebSocket() { return hasEnableWebSocket; }
        public boolean hasAuthentication() { return hasAuthentication; }
        public boolean hasMessageSizeLimit() { return hasMessageSizeLimit; }
        public boolean hasConnectTimeout() { return hasConnectTimeout; }
        public boolean hasAllowedOrigins() { return hasAllowedOrigins; }
        public boolean hasErrorHandler() { return hasErrorHandler; }
        public boolean hasCritical() { return criticalCount() > 0; }
        public boolean hasHigh() { return highCount() > 0; }

                public String schemaVersion() { return schemaVersion; }

public String toSummary() {
            StringBuilder sb = new StringBuilder();
            sb.append("=== WebSocket Analysis Report ===\n");
            sb.append("Schema version: ").append(schemaVersion).append("\n");
            sb.append("WebSocket endpoint classes: ").append(websocketEndpointCount).append("\n");
            sb.append("WebSocket config classes: ").append(websocketConfigClassCount).append("\n");
            sb.append("Endpoints without auth: ").append(endpointsWithoutAuthCount).append("\n");
            sb.append("Has WebSocket config: ").append(hasWebSocketConfig).append("\n");
            sb.append("Has @EnableWebSocket: ").append(hasEnableWebSocket).append("\n");
            sb.append("Has authentication: ").append(hasAuthentication).append("\n");
            sb.append("Has message size limit: ").append(hasMessageSizeLimit).append("\n");
            sb.append("Has connect timeout: ").append(hasConnectTimeout).append("\n");
            sb.append("Has allowed origins: ").append(hasAllowedOrigins).append("\n");
            sb.append("Has error handler: ").append(hasErrorHandler).append("\n\n");
            sb.append("Total findings: ").append(totalFindings()).append("\n");
            sb.append("  Critical: ").append(criticalCount()).append("\n");
            sb.append("  High: ").append(highCount()).append("\n");
            sb.append("  Medium: ").append(mediumCount()).append("\n");
            sb.append("  Low: ").append(lowCount()).append("\n\n");
            for (WebSocketFinding f : findings) {
                sb.append("[").append(f.severity()).append("] ")
                    .append(f.ruleId()).append(" - ")
                    .append(f.filePath()).append(": ")
                    .append(f.description()).append("\n")
                    .append("    Recommendation: ").append(f.recommendation()).append("\n");
            }
            return sb.toString();
        }
    }
}
