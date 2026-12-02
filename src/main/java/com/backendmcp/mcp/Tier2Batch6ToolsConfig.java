package com.backendmcp.mcp;

import com.backendmcp.analysis.dto.DtoEntityMappingAnalyzer;
import com.backendmcp.analysis.dto.DtoEntityMappingAnalyzer.DtoEntityMappingAnalysisResult;
import com.backendmcp.analysis.memory.MemoryLeakAnalyzer;
import com.backendmcp.analysis.memory.MemoryLeakAnalyzer.MemoryLeakAnalysisResult;
import com.backendmcp.analysis.response.ResponseStandardAnalyzer;
import com.backendmcp.analysis.response.ResponseStandardAnalyzer.ResponseStandardAnalysisResult;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;

/**
 * Tier 2 Batch 6 MCP tools: memory, DTO mapping, response standardization analyzers.
 * <p>
 * Registers tools for:
 * <ul>
 *   <li>{@code analyze_memory_leaks} — ThreadLocal, static collections, unclosed resources</li>
 *   <li>{@code analyze_dto_entity_mapping} — MapStruct/ModelMapper, unmapped fields, circular refs</li>
 *   <li>{@code analyze_response_standard} — RFC 7807 Problem Detail, consistent error responses</li>
 * </ul>
 */
@Configuration
public class Tier2Batch6ToolsConfig {

    /* --------------------------------------------------------------- */
    /* Memory Leaks                                                    */
    /* --------------------------------------------------------------- */

    @Bean
    public ToolCallback analyzeMemoryLeaks() {
        return McpToolsConfig.tool("analyze_memory_leaks",
                "Analyze memory leaks: ThreadLocal, static collections, unclosed resources, anonymous inner classes, session scope objects.",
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
                    MemoryLeakAnalyzer analyzer = new MemoryLeakAnalyzer();
                    MemoryLeakAnalysisResult result = analyzer.analyze(backend, mcpConfig);
                    return result.toSummary();
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    /* --------------------------------------------------------------- */
    /* DTO-Entity Mapping                                              */
    /* --------------------------------------------------------------- */

    @Bean
    public ToolCallback analyzeDtoEntityMapping() {
        return McpToolsConfig.tool("analyze_dto_entity_mapping",
                "Analyze DTO-entity mapping: MapStruct/ModelMapper usage, unmapped fields, circular references, manual mapping, entities exposed directly.",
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
                    DtoEntityMappingAnalyzer analyzer = new DtoEntityMappingAnalyzer();
                    DtoEntityMappingAnalysisResult result = analyzer.analyze(backend, mcpConfig);
                    return result.toSummary();
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    /* --------------------------------------------------------------- */
    /* Response Standard                                               */
    /* --------------------------------------------------------------- */

    @Bean
    public ToolCallback analyzeResponseStandard() {
        return McpToolsConfig.tool("analyze_response_standard",
                "Analyze response standardization: RFC 7807 Problem Detail, inconsistent error responses, raw exception messages, missing global exception handler.",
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
                    ResponseStandardAnalyzer analyzer = new ResponseStandardAnalyzer();
                    ResponseStandardAnalysisResult result = analyzer.analyze(backend, mcpConfig);
                    return result.toSummary();
                },
                McpToolsConfig::coverageGateFromArgs);
    }
}
