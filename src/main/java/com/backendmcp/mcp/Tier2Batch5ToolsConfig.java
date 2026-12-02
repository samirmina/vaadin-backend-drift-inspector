package com.backendmcp.mcp;

import com.backendmcp.analysis.actuator.ActuatorExposureAnalyzer;
import com.backendmcp.analysis.actuator.ActuatorExposureAnalyzer.ActuatorExposureAnalysisResult;
import com.backendmcp.analysis.backward.BackwardCompatibilityAnalyzer;
import com.backendmcp.analysis.backward.BackwardCompatibilityAnalyzer.BackwardCompatibilityAnalysisResult;
import com.backendmcp.analysis.interceptors.InterceptorsFiltersAnalyzer;
import com.backendmcp.analysis.interceptors.InterceptorsFiltersAnalyzer.InterceptorsFiltersAnalysisResult;
import com.backendmcp.analysis.swagger.SwaggerExposureAnalyzer;
import com.backendmcp.analysis.swagger.SwaggerExposureAnalyzer.SwaggerExposureAnalysisResult;
import com.backendmcp.analysis.versioning.ApiVersioningAnalyzer;
import com.backendmcp.analysis.versioning.ApiVersioningAnalyzer.ApiVersioningAnalysisResult;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;

/**
 * Tier 2 Batch 5 MCP tools: API and exposure analyzers.
 * <p>
 * Overlap isolation: API versioning/backward-compat/swagger exposure overlap with Specmatic/Swagger MCP.
 * Disabled by default; enable with mcp.tools.overlap.enabled=true.
 * Registers tools for:
 * <ul>
 *   <li>{@code analyze_api_versioning} — API versioning strategy, deprecated endpoints</li>
 *   <li>{@code analyze_backward_compat} — Breaking change detection, endpoint paths, enum values</li>
 *   <li>{@code analyze_actuator_exposure} — Actuator endpoint exposure, sensitive endpoints</li>
 *   <li>{@code analyze_swagger_exposure} — Swagger UI, API docs exposure, OpenAPI config</li>
 *   <li>{@code analyze_interceptors_filters} — HandlerInterceptor, Filter, registration, ordering</li>
 * </ul>
 */
@Configuration
@ConditionalOnProperty(prefix = "mcp.tools.overlap", name = "enabled", havingValue = "true", matchIfMissing = false)
public class Tier2Batch5ToolsConfig {

    /* --------------------------------------------------------------- */
    /* API Versioning                                                  */
    /* --------------------------------------------------------------- */

    @Bean
    public ToolCallback analyzeApiVersioning() {
        return McpToolsConfig.tool("analyze_api_versioning",
                "Analyze API versioning: version in path/param/header, deprecated endpoints, mixed strategies, controllers without version.",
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
                    ApiVersioningAnalyzer analyzer = new ApiVersioningAnalyzer();
                    ApiVersioningAnalysisResult result = analyzer.analyze(backend, mcpConfig);
                    return result.toSummary();
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    /* --------------------------------------------------------------- */
    /* Backward Compatibility                                          */
    /* --------------------------------------------------------------- */

    @Bean
    public ToolCallback analyzeBackwardCompat() {
        return McpToolsConfig.tool("analyze_backward_compat",
                "Analyze backward compatibility: public methods, endpoint paths, enum values, request body types, potential breaking changes.",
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
                    BackwardCompatibilityAnalyzer analyzer = new BackwardCompatibilityAnalyzer();
                    BackwardCompatibilityAnalysisResult result = analyzer.analyze(backend, mcpConfig);
                    return result.toSummary();
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    /* --------------------------------------------------------------- */
    /* Actuator Exposure                                               */
    /* --------------------------------------------------------------- */

    @Bean
    public ToolCallback analyzeActuatorExposure() {
        return McpToolsConfig.tool("analyze_actuator_exposure",
                "Analyze Actuator endpoint exposure: sensitive endpoints (env, beans, mappings, trace), health/info config, missing dependency.",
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
                    ActuatorExposureAnalyzer analyzer = new ActuatorExposureAnalyzer();
                    ActuatorExposureAnalysisResult result = analyzer.analyze(backend, mcpConfig);
                    return result.toSummary();
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    /* --------------------------------------------------------------- */
    /* Swagger Exposure                                                */
    /* --------------------------------------------------------------- */

    @Bean
    public ToolCallback analyzeSwaggerExposure() {
        return McpToolsConfig.tool("analyze_swagger_exposure",
                "Analyze Swagger/OpenAPI exposure: Swagger UI, API docs endpoints, API info, profile config, missing dependency.",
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
                    SwaggerExposureAnalyzer analyzer = new SwaggerExposureAnalyzer();
                    SwaggerExposureAnalysisResult result = analyzer.analyze(backend, mcpConfig);
                    return result.toSummary();
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    /* --------------------------------------------------------------- */
    /* Interceptors & Filters                                          */
    /* --------------------------------------------------------------- */

    @Bean
    public ToolCallback analyzeInterceptorsFilters() {
        return McpToolsConfig.tool("analyze_interceptors_filters",
                "Analyze interceptors and filters: HandlerInterceptor, Filter, registration, ordering, URL patterns, auth/logging interceptors.",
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
                    InterceptorsFiltersAnalyzer analyzer = new InterceptorsFiltersAnalyzer();
                    InterceptorsFiltersAnalysisResult result = analyzer.analyze(backend, mcpConfig);
                    return result.toSummary();
                },
                McpToolsConfig::coverageGateFromArgs);
    }
}
