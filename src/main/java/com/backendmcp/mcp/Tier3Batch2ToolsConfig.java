package com.backendmcp.mcp;

import com.backendmcp.analysis.docs.ApiDocsGenerator;
import com.backendmcp.analysis.docs.ApiDocsGenerator.ApiDocsAnalysisResult;
import com.backendmcp.analysis.infrastructure.DockerfileK8sAnalyzer;
import com.backendmcp.analysis.infrastructure.DockerfileK8sAnalyzer.DockerfileK8sAnalysisResult;
import com.backendmcp.analysis.refactoring.RefactoringSuggestionAnalyzer;
import com.backendmcp.analysis.refactoring.RefactoringSuggestionAnalyzer.RefactoringSuggestionAnalysisResult;
import com.backendmcp.analysis.testing.TestQualityAnalyzer;
import com.backendmcp.analysis.testing.TestQualityAnalyzer.TestQualityAnalysisResult;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Tier 3 Batch 2 MCP tools: refactoring, infrastructure, API docs, test quality analyzers.
 * <p>
 * Registers tools for:
 * <ul>
 *   <li>{@code suggest_refactoring} — refactoring suggestions (long methods, large classes, etc.)</li>
 *   <li>{@code analyze_dockerfile_k8s} — Dockerfile/K8s/Docker Compose best practices</li>
 *   <li>{@code generate_api_docs} — API documentation from controller annotations</li>
 *   <li>{@code analyze_test_quality} — test quality issues (missing assertions, empty tests)</li>
 * </ul>
 */
@Configuration
public class Tier3Batch2ToolsConfig {

    /* --------------------------------------------------------------- */
    /* Refactoring Suggestions                                         */
    /* --------------------------------------------------------------- */

    @Bean
    public ToolCallback suggestRefactoring() {
        return McpToolsConfig.tool("suggest_refactoring",
                "Suggest refactoring opportunities: long methods, large classes, long parameter lists, deep nesting, magic numbers, god classes.",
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
                    RefactoringSuggestionAnalyzer analyzer = new RefactoringSuggestionAnalyzer();
                    RefactoringSuggestionAnalysisResult result = analyzer.analyze(backend, mcpConfig);
                    return result.toSummary();
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    /* --------------------------------------------------------------- */
    /* Dockerfile / Kubernetes                                         */
    /* --------------------------------------------------------------- */

    @Bean
    public ToolCallback analyzeDockerfileK8s() {
        return McpToolsConfig.tool("analyze_dockerfile_k8s",
                "Analyze Dockerfile, Kubernetes, and Docker Compose files for best practices: latest tags, root user, resource limits, probes, privileged containers, hardcoded secrets.",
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
                    DockerfileK8sAnalyzer analyzer = new DockerfileK8sAnalyzer();
                    DockerfileK8sAnalysisResult result = analyzer.analyze(backend, mcpConfig);
                    return result.toSummary();
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    /* --------------------------------------------------------------- */
    /* API Documentation                                               */
    /* --------------------------------------------------------------- */

    @Bean
    public ToolCallback generateApiDocs() {
        return McpToolsConfig.tool("generate_api_docs",
                "Generate API documentation from Spring Boot controller annotations: endpoints, HTTP methods, paths, path variables, request params, response status.",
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
                    ApiDocsGenerator analyzer = new ApiDocsGenerator();
                    ApiDocsAnalysisResult result = analyzer.analyze(backend);
                    return result.toSummary();
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    /* --------------------------------------------------------------- */
    /* Test Quality                                                    */
    /* --------------------------------------------------------------- */

    @Bean
    public ToolCallback analyzeTestQuality() {
        return McpToolsConfig.tool("analyze_test_quality",
                "Analyze test quality: tests without assertions, empty test methods, ignored tests, hardcoded test data.",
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
                    TestQualityAnalyzer analyzer = new TestQualityAnalyzer();
                    TestQualityAnalysisResult result = analyzer.analyze(backend, mcpConfig);
                    return result.toSummary();
                },
                McpToolsConfig::coverageGateFromArgs);
    }
}
