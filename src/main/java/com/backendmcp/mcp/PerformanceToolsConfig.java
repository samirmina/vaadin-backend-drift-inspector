package com.backendmcp.mcp;

import com.backendmcp.benchmark.BenchmarkAnalyzer;
import com.backendmcp.performance.PerformanceAnalyzer;
import com.backendmcp.performance.PerformanceIssue;
import com.backendmcp.performance.PerformanceProfile;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Comparator;
import java.util.Map;

/**
 * Performance-related MCP tools.
 */
@Configuration
public class PerformanceToolsConfig {

    @Bean
    public ToolCallback analyzePerformance() {
        return McpToolsConfig.tool("analyze_performance",
                "Analyze performance patterns in a Spring Boot backend project. Detects N+1 query patterns, N+1 controller calls, lazy loading issues, synchronous calls in async contexts, blocking I/O in reactive endpoints, missing @Transactional on write operations, and inefficient stream operations.",
                McpToolsConfig.BACKEND_ONLY_SCHEMA,
                args -> {
                    Path backend = Paths.get((String) args.get("backendRoot"));
                    com.backendmcp.config.DriftInspectorConfig config;
                    try { config = com.backendmcp.config.ConfigLoader.load(java.nio.file.Paths.get((String) args.getOrDefault("configFile", "drift-inspector.yaml"))); } catch (Exception e) { config = new com.backendmcp.config.DriftInspectorConfig(); }
                    PerformanceProfile result = new PerformanceAnalyzer(backend).analyze(backend, config);
                    return performanceSummary(result);
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    @Bean
    public ToolCallback benchmarkAnalysis() {
        return McpToolsConfig.tool("benchmark_analysis",
                "Benchmark backend-mcp analyzers by running each multiple times and measuring execution time. Helps identify performance bottlenecks in large codebases.",
                """
                {
                  "type": "object",
                  "properties": {
                    "backendRoot": { "type": "string", "description": "Path to backend source root" },
                    "vaadinRoot": { "type": "string", "description": "Path to Vaadin source root" },
                    "iterations": { "type": "integer", "description": "Number of iterations per analyzer (default 3)" }
                  },
                  "required": ["backendRoot"]
                }""",
                args -> {
                    Path backend = Paths.get((String) args.get("backendRoot"));
                    Path vaadin = args.containsKey("vaadinRoot")
                            ? Paths.get((String) args.get("vaadinRoot"))
                            : null;
                    int iterations = args.containsKey("iterations")
                            ? ((Number) args.get("iterations")).intValue()
                            : 3;
                    BenchmarkAnalyzer.BenchmarkResult result =
                            BenchmarkAnalyzer.benchmark(backend, vaadin, iterations);
                    try {
                        return new com.fasterxml.jackson.databind.ObjectMapper()
                                .writerWithDefaultPrettyPrinter().writeValueAsString(result.toMap());
                    } catch (Exception e) {
                        return McpToolsConfig.errorJson("TOOL_EXECUTION_ERROR", e.getMessage());
                    }
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    private static String performanceSummary(PerformanceProfile result) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== Performance Profile Report ===\n");
        sb.append("Total Classes: ").append(result.totalClasses()).append("\n");
        sb.append("Total Methods: ").append(result.totalMethods()).append("\n");
        sb.append("Total Issues: ").append(result.totalIssues()).append("\n");
        sb.append("  Critical: ").append(result.criticalIssues()).append("\n");
        sb.append("  High: ").append(result.highIssues()).append("\n");
        sb.append("  Medium: ").append(result.mediumIssues()).append("\n");
        sb.append("  Low: ").append(result.lowIssues()).append("\n\n");

        if (result.totalIssues() == 0) {
            sb.append("No performance issues found.\n");
            return sb.toString();
        }

        sb.append("Issues:\n");
        result.issues().stream()
            .sorted(Comparator.comparing(PerformanceIssue::severity)
                .thenComparing(PerformanceIssue::className)
                .thenComparing(PerformanceIssue::methodName))
            .forEach(i -> sb.append("  ")
                .append("[").append(i.severity()).append("] ")
                .append(i.className()).append("#").append(i.methodName())
                .append(" (line ").append(i.lineNumber()).append(")\n")
                .append("    ").append(i.issueType()).append(": ")
                .append(i.description()).append("\n")
                .append("    Suggestion: ").append(i.suggestion()).append("\n"));
        return sb.toString();
    }
}
