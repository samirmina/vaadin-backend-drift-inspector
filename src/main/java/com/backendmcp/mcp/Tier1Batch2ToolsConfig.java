package com.backendmcp.mcp;

import com.backendmcp.analysis.config.ConfigPropertiesAnalyzer;
import com.backendmcp.analysis.config.ConfigPropertiesAnalyzer.ConfigPropertiesAnalysisResult;
import com.backendmcp.analysis.health.HealthAnalyzer;
import com.backendmcp.analysis.health.HealthAnalyzer.HealthAnalysisResult;
import com.backendmcp.analysis.i18n.I18nAnalyzer;
import com.backendmcp.analysis.i18n.I18nAnalyzer.I18nAnalysisResult;
import com.backendmcp.analysis.logging.LoggingAnalyzer;
import com.backendmcp.analysis.logging.LoggingAnalyzer.LoggingAnalysisResult;
import com.backendmcp.analysis.ratelimit.RateLimitingAnalyzer;
import com.backendmcp.analysis.ratelimit.RateLimitingAnalyzer.RateLimitingAnalysisResult;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;

/**
 * Tier 1 Batch 2 MCP tools: backend reliability and observability analyzers.
 * <p>
 * Registers tools for:
 * <ul>
 *   <li>{@code analyze_config_properties} — @ConfigurationProperties binding validation</li>
 *   <li>{@code analyze_i18n} — MessageSource, hardcoded strings, message properties</li>
 *   <li>{@code analyze_rate_limiting} — Circuit breaker, rate limiter on HTTP clients</li>
 *   <li>{@code analyze_logging} — SLF4J, System.out, sensitive data in logs</li>
 *   <li>{@code analyze_health} — Actuator, health indicators, endpoint exposure</li>
 * </ul>
 */
@Configuration
public class Tier1Batch2ToolsConfig {

    /* --------------------------------------------------------------- */
    /* Configuration Properties                                        */
    /* --------------------------------------------------------------- */

    @Bean
    public ToolCallback analyzeConfigProperties() {
        return McpToolsConfig.tool("analyze_config_properties",
                "Analyze @ConfigurationProperties binding: missing prefix, missing @ConstructorBinding on records, unmapped configuration keys.",
                """
                {
                  "type": "object",
                  "properties": {
                    "backendRoot": { "type": "string", "description": "Path to backend source root" },
                    "configFile": { "type": "string", "description": "Optional config file path (default drift-inspector.yaml)" }
                  },
                  "required": ["backendRoot"]
                }""",
                args -> {
                    Path backend = Paths.get((String) args.get("backendRoot"));
                    com.backendmcp.config.DriftInspectorConfig mcpConfig = McpToolsConfig.loadMcpConfig(args);
                    ConfigPropertiesAnalyzer analyzer = new ConfigPropertiesAnalyzer();
                    ConfigPropertiesAnalysisResult result = analyzer.analyze(backend, mcpConfig);
                    return result.toSummary();
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    /* --------------------------------------------------------------- */
    /* Internationalization                                            */
    /* --------------------------------------------------------------- */

    @Bean
    public ToolCallback analyzeI18n() {
        return McpToolsConfig.tool("analyze_i18n",
                "Analyze internationalization: MessageSource bean, hardcoded user-facing strings, message properties files, missing default messages.",
                """
                {
                  "type": "object",
                  "properties": {
                    "backendRoot": { "type": "string", "description": "Path to backend source root" },
                    "configFile": { "type": "string", "description": "Optional config file path (default drift-inspector.yaml)" }
                  },
                  "required": ["backendRoot"]
                }""",
                args -> {
                    Path backend = Paths.get((String) args.get("backendRoot"));
                    com.backendmcp.config.DriftInspectorConfig mcpConfig = McpToolsConfig.loadMcpConfig(args);
                    I18nAnalyzer analyzer = new I18nAnalyzer();
                    I18nAnalysisResult result = analyzer.analyze(backend, mcpConfig);
                    return result.toSummary();
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    /* --------------------------------------------------------------- */
    /* Rate Limiting                                                   */
    /* --------------------------------------------------------------- */

    @Bean
    public ToolCallback analyzeRateLimiting() {
        return McpToolsConfig.tool("analyze_rate_limiting",
                "Analyze rate limiting and circuit breakers: RestTemplate/WebClient without resilience, controllers without protection, missing resilience4j dependency/config.",
                """
                {
                  "type": "object",
                  "properties": {
                    "backendRoot": { "type": "string", "description": "Path to backend source root" },
                    "configFile": { "type": "string", "description": "Optional config file path (default drift-inspector.yaml)" }
                  },
                  "required": ["backendRoot"]
                }""",
                args -> {
                    Path backend = Paths.get((String) args.get("backendRoot"));
                    com.backendmcp.config.DriftInspectorConfig mcpConfig = McpToolsConfig.loadMcpConfig(args);
                    RateLimitingAnalyzer analyzer = new RateLimitingAnalyzer();
                    RateLimitingAnalysisResult result = analyzer.analyze(backend, mcpConfig);
                    return result.toSummary();
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    /* --------------------------------------------------------------- */
    /* Logging                                                         */
    /* --------------------------------------------------------------- */

    @Bean
    public ToolCallback analyzeLogging() {
        return McpToolsConfig.tool("analyze_logging",
                "Analyze logging: missing SLF4J Logger, System.out/System.err usage, printStackTrace, sensitive data in logs, missing log level/pattern config.",
                """
                {
                  "type": "object",
                  "properties": {
                    "backendRoot": { "type": "string", "description": "Path to backend source root" },
                    "configFile": { "type": "string", "description": "Optional config file path (default drift-inspector.yaml)" }
                  },
                  "required": ["backendRoot"]
                }""",
                args -> {
                    Path backend = Paths.get((String) args.get("backendRoot"));
                    com.backendmcp.config.DriftInspectorConfig mcpConfig = McpToolsConfig.loadMcpConfig(args);
                    LoggingAnalyzer analyzer = new LoggingAnalyzer();
                    LoggingAnalysisResult result = analyzer.analyze(backend, mcpConfig);
                    return result.toSummary();
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    /* --------------------------------------------------------------- */
    /* Health                                                          */
    /* --------------------------------------------------------------- */

    @Bean
    public ToolCallback analyzeHealth() {
        return McpToolsConfig.tool("analyze_health",
                "Analyze Actuator health: missing actuator dependency, missing HealthIndicator, missing management/health/endpoint config, sensitive endpoints exposed.",
                """
                {
                  "type": "object",
                  "properties": {
                    "backendRoot": { "type": "string", "description": "Path to backend source root" },
                    "configFile": { "type": "string", "description": "Optional config file path (default drift-inspector.yaml)" }
                  },
                  "required": ["backendRoot"]
                }""",
                args -> {
                    Path backend = Paths.get((String) args.get("backendRoot"));
                    com.backendmcp.config.DriftInspectorConfig mcpConfig = McpToolsConfig.loadMcpConfig(args);
                    HealthAnalyzer analyzer = new HealthAnalyzer();
                    HealthAnalysisResult result = analyzer.analyze(backend, mcpConfig);
                    return result.toSummary();
                },
                McpToolsConfig::coverageGateFromArgs);
    }
}
