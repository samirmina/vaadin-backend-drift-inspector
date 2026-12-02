package com.backendmcp.mcp;

import com.backendmcp.security.SecurityDeepScanAnalyzer;
import com.backendmcp.security.SecurityDeepScanReport;
import com.backendmcp.security.SecurityFinding;
import com.backendmcp.security.SecurityIntentAnalyzer;
import com.backendmcp.security.SecurityIntentReport;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;

/**
 * Security-related MCP tools.
 * <p>
 * Overlap isolation: these tools overlap with Semgrep MCP (broad SAST/rule engine).
 * They remain available for Spring/Vaadin-aware context but are disabled by default
 * to avoid duplicate MCP surface area. Enable with mcp.tools.overlap.enabled=true.
 */
@Configuration
@ConditionalOnProperty(prefix = "mcp.tools.overlap", name = "enabled", havingValue = "true", matchIfMissing = false)
public class SecurityToolsConfig {

    @Bean
    public ToolCallback securityScan() {
        return McpToolsConfig.tool("security_scan",
                "Run security intent analysis on Spring Boot backend to find vulnerabilities and security issues.",
                McpToolsConfig.BACKEND_ONLY_SCHEMA,
                args -> {
                    Path backend = Paths.get((String) args.get("backendRoot"));
                    String configFile = (String) args.getOrDefault("configFile", "drift-inspector.yaml");
                    com.backendmcp.config.DriftInspectorConfig config;
                    try { config = com.backendmcp.config.ConfigLoader.load(java.nio.file.Paths.get(configFile)); } catch (Exception e) { config = new com.backendmcp.config.DriftInspectorConfig(); }
                    SecurityIntentAnalyzer analyzer = new SecurityIntentAnalyzer(backend);
                    SecurityIntentReport report = analyzer.analyze(backend, config);
                    StringBuilder sb = new StringBuilder();
                    sb.append("=== Security Scan Report ===\n");
                    sb.append("Total findings: ").append(report.getTotalFindings()).append("\n");
                    sb.append("Critical: ").append(report.getCriticalCount()).append("\n");
                    sb.append("High: ").append(report.getHighCount()).append("\n");
                    sb.append("Medium: ").append(report.getMediumCount()).append("\n");
                    sb.append("Low: ").append(report.getLowCount()).append("\n\n");
                    for (SecurityFinding f : report.getFindings()) {
                        sb.append("[").append(f.getSeverity()).append("] ")
                                .append(f.getClassName()).append(".").append(f.getMethodName())
                                .append(" - ").append(f.getDescription()).append("\n");
                    }
                    return sb.toString();
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    @Bean
    public ToolCallback securityDeepScan() {
        return McpToolsConfig.tool("security_deep_scan",
                "Run deep security scan on Spring Boot backend: detects hardcoded secrets, insecure random, path traversal, XXE, and SSRF vulnerabilities.",
                McpToolsConfig.BACKEND_ONLY_SCHEMA,
                args -> {
                    Path backend = Paths.get((String) args.get("backendRoot"));
                    com.backendmcp.config.DriftInspectorConfig config = McpToolsConfig.loadMcpConfig(args);
                    SecurityDeepScanAnalyzer analyzer = new SecurityDeepScanAnalyzer();
                    SecurityDeepScanReport report = analyzer.analyze(backend, config);
                    StringBuilder sb = new StringBuilder();
                    sb.append("=== Security Deep Scan Report ===\n");
                    sb.append("Total findings: ").append(report.getTotalFindings()).append("\n");
                    sb.append("Critical: ").append(report.getCriticalCount()).append("\n");
                    sb.append("High: ").append(report.getHighCount()).append("\n");
                    sb.append("Medium: ").append(report.getMediumCount()).append("\n");
                    sb.append("Low: ").append(report.getLowCount()).append("\n\n");
                    for (SecurityFinding f : report.getFindings()) {
                        sb.append("[").append(f.getSeverity()).append("] ")
                                .append(f.getRuleId()).append(" - ")
                                .append(f.getClassName()).append(": ")
                                .append(f.getDescription()).append("\n")
                                .append("    Recommendation: ").append(f.getRecommendation()).append("\n");
                    }
                    return sb.toString();
                },
                McpToolsConfig::coverageGateFromArgs);
    }
}
