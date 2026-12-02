package com.backendmcp.mcp;

import com.backendmcp.analysis.async.AsyncReactiveAnalyzer;
import com.backendmcp.analysis.async.AsyncReactiveAnalyzer.AsyncReactiveAnalysisResult;
import com.backendmcp.analysis.caching.CachingAnalyzer;
import com.backendmcp.analysis.caching.CachingAnalyzer.CachingAnalysisResult;
import com.backendmcp.analysis.db.DbMigrationAnalyzer;
import com.backendmcp.analysis.db.DbMigrationAnalyzer.DbMigrationAnalysisResult;
import com.backendmcp.analysis.exception.ExceptionHandlingAnalyzer;
import com.backendmcp.analysis.exception.ExceptionHandlingAnalyzer.ExceptionHandlingAnalysisResult;
import com.backendmcp.analysis.validation.ValidationAnalyzer;
import com.backendmcp.analysis.validation.ValidationAnalyzer.ValidationAnalysisResult;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;

/**
 * Tier 1 Batch 1 MCP tools: core backend reliability analyzers.
 * <p>
 * Registers tools for:
 * <ul>
 *   <li>{@code analyze_db_migration} — Flyway/Liquibase migration drift detection</li>
 *   <li>{@code analyze_exception_handling} — @ControllerAdvice, unhandled exceptions</li>
 *   <li>{@code analyze_validation} — Bean Validation constraints on DTOs/entities/services</li>
 *   <li>{@code analyze_caching} — @EnableCaching, @Cacheable, @CacheEvict usage</li>
 *   <li>{@code analyze_async_reactive} — Blocking calls in async/reactive contexts</li>
 * </ul>
 */
@Configuration
public class Tier1Batch1ToolsConfig {

    /* --------------------------------------------------------------- */
    /* Database Migration                                              */
    /* --------------------------------------------------------------- */

    @Bean
    public ToolCallback analyzeDbMigration() {
        return McpToolsConfig.tool("analyze_db_migration",
                "Analyze database migration configuration and state: Flyway/Liquibase scripts, missing baselines, duplicate versions, migrations without config.",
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
                    DbMigrationAnalyzer analyzer = new DbMigrationAnalyzer();
                    DbMigrationAnalysisResult result = analyzer.analyze(backend, mcpConfig);
                    return result.toSummary();
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    /* --------------------------------------------------------------- */
    /* Exception Handling                                              */
    /* --------------------------------------------------------------- */

    @Bean
    public ToolCallback analyzeExceptionHandling() {
        return McpToolsConfig.tool("analyze_exception_handling",
                "Analyze exception handling configuration: missing @ControllerAdvice, controllers without local handlers, unhandled exception types, custom exceptions without @ResponseStatus.",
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
                    ExceptionHandlingAnalyzer analyzer = new ExceptionHandlingAnalyzer();
                    ExceptionHandlingAnalysisResult result = analyzer.analyze(backend, mcpConfig);
                    return result.toSummary();
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    /* --------------------------------------------------------------- */
    /* Validation                                                      */
    /* --------------------------------------------------------------- */

    @Bean
    public ToolCallback analyzeValidation() {
        return McpToolsConfig.tool("analyze_validation",
                "Analyze Bean Validation configuration: DTOs without constraints, @RequestBody without @Valid, services without @Validated, entities without field constraints.",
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
                    ValidationAnalyzer analyzer = new ValidationAnalyzer();
                    ValidationAnalysisResult result = analyzer.analyze(backend, mcpConfig);
                    return result.toSummary();
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    /* --------------------------------------------------------------- */
    /* Caching                                                         */
    /* --------------------------------------------------------------- */

    @Bean
    public ToolCallback analyzeCaching() {
        return McpToolsConfig.tool("analyze_caching",
                "Analyze caching configuration: missing @EnableCaching, @Cacheable without names, @CacheEvict without @Cacheable, missing TTL, side effects on @Cacheable methods.",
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
                    CachingAnalyzer analyzer = new CachingAnalyzer();
                    CachingAnalysisResult result = analyzer.analyze(backend, mcpConfig);
                    return result.toSummary();
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    /* --------------------------------------------------------------- */
    /* Async / Reactive                                                */
    /* --------------------------------------------------------------- */

    @Bean
    public ToolCallback analyzeAsyncReactive() {
        return McpToolsConfig.tool("analyze_async_reactive",
                "Analyze async and reactive patterns: blocking calls in @Async/reactive methods, @Async without @EnableAsync, Mono/Flux without error handlers, sync I/O in async contexts.",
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
                    AsyncReactiveAnalyzer analyzer = new AsyncReactiveAnalyzer();
                    AsyncReactiveAnalysisResult result = analyzer.analyze(backend, mcpConfig);
                    return result.toSummary();
                },
                McpToolsConfig::coverageGateFromArgs);
    }
}
