package com.backendmcp.mcp;

import com.backendmcp.analysis.multitenancy.MultiTenancyAnalyzer;
import com.backendmcp.analysis.multitenancy.MultiTenancyAnalyzer.MultiTenancyAnalysisResult;
import com.backendmcp.analysis.resilience.CircuitBreakerAnalyzer;
import com.backendmcp.analysis.resilience.CircuitBreakerAnalyzer.CircuitBreakerAnalysisResult;
import com.backendmcp.analysis.threading.ThreadPoolAnalyzer;
import com.backendmcp.analysis.threading.ThreadPoolAnalyzer.ThreadPoolAnalysisResult;
import com.backendmcp.analysis.tracing.DistributedTracingAnalyzer;
import com.backendmcp.analysis.tracing.DistributedTracingAnalyzer.DistributedTracingAnalysisResult;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Tier 3 Batch 3 MCP tools: circuit breaker, distributed tracing, multi-tenancy, thread pool analyzers.
 * <p>
 * Registers tools for:
 * <ul>
 *   <li>{@code analyze_circuit_breaker} — circuit breaker config, missing fallbacks, external calls without CB</li>
 *   <li>{@code analyze_distributed_tracing} — OpenTelemetry/Sleuth, span annotations, trace ID, exporters</li>
 *   <li>{@code analyze_multi_tenancy} — tenant context, repository filtering, cross-tenant leak risks</li>
 *   <li>{@code analyze_thread_pools} — TaskExecutor config, queue bounds, rejection policies, @Async usage</li>
 * </ul>
 */
@Configuration
public class Tier3Batch3ToolsConfig {

    /* --------------------------------------------------------------- */
    /* Circuit Breaker                                                 */
    /* --------------------------------------------------------------- */

    @Bean
    public ToolCallback analyzeCircuitBreaker() {
        return McpToolsConfig.tool("analyze_circuit_breaker",
                "Analyze circuit breaker configuration: @CircuitBreaker usage, missing fallback methods, default configs, external calls without CB protection.",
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
                    CircuitBreakerAnalyzer analyzer = new CircuitBreakerAnalyzer();
                    CircuitBreakerAnalysisResult result = analyzer.analyze(backend, mcpConfig);
                    return result.toSummary();
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    /* --------------------------------------------------------------- */
    /* Distributed Tracing                                             */
    /* --------------------------------------------------------------- */

    @Bean
    public ToolCallback analyzeDistributedTracing() {
        return McpToolsConfig.tool("analyze_distributed_tracing",
                "Analyze distributed tracing: OpenTelemetry/Sleuth dependencies, span annotations, trace ID propagation, baggage, sampling, exporter configuration.",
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
                    DistributedTracingAnalyzer analyzer = new DistributedTracingAnalyzer();
                    DistributedTracingAnalysisResult result = analyzer.analyze(backend, mcpConfig);
                    return result.toSummary();
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    /* --------------------------------------------------------------- */
    /* Multi-Tenancy                                                   */
    /* --------------------------------------------------------------- */

    @Bean
    public ToolCallback analyzeMultiTenancy() {
        return McpToolsConfig.tool("analyze_multi_tenancy",
                "Analyze multi-tenancy: tenant context annotations, repository tenant filtering, tenant resolver, hardcoded tenant IDs, cross-tenant leak risks.",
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
                    MultiTenancyAnalyzer analyzer = new MultiTenancyAnalyzer();
                    MultiTenancyAnalysisResult result = analyzer.analyze(backend, mcpConfig);
                    return result.toSummary();
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    /* --------------------------------------------------------------- */
    /* Thread Pools                                                    */
    /* --------------------------------------------------------------- */

    @Bean
    public ToolCallback analyzeThreadPools() {
        return McpToolsConfig.tool("analyze_thread_pools",
                "Analyze thread pool configuration: TaskExecutor beans, @Async usage, queue bounds, thread name prefixes, rejection policies, pool size limits.",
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
                    ThreadPoolAnalyzer analyzer = new ThreadPoolAnalyzer();
                    ThreadPoolAnalysisResult result = analyzer.analyze(backend, mcpConfig);
                    return result.toSummary();
                },
                McpToolsConfig::coverageGateFromArgs);
    }
}
