package com.backendmcp.mcp;

import com.backendmcp.analysis.license.LicenseComplianceScanner;
import com.backendmcp.analysis.license.LicenseComplianceScanner.LicenseComplianceAnalysisResult;
import com.backendmcp.analysis.quality.CodeQualityAnalyzer;
import com.backendmcp.analysis.quality.CodeQualityAnalyzer.CodeQualityAnalysisResult;
import com.backendmcp.analysis.vulnerability.DependencyVulnerabilityScanner;
import com.backendmcp.analysis.vulnerability.DependencyVulnerabilityScanner.DependencyVulnerabilityAnalysisResult;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;

/**
 * Tier 3 Batch 1 MCP tools: vulnerability, license, code quality analyzers.
 * <p>
 * Overlap isolation: dependency vulnerability/license scanning overlaps with Maven/Semgrep MCP.
 * Disabled by default; enable with mcp.tools.overlap.enabled=true.
 * Registers tools for:
 * <ul>
 *   <li>{@code scan_dependency_vulnerabilities} — dependency versions, unpinned versions, LATEST/RELEASE</li>
 *   <li>{@code scan_license_compliance} — GPL, LGPL, MIT, Apache, BSD, unknown licenses</li>
 *   <li>{@code analyze_code_quality} — cyclomatic complexity, long methods, magic numbers, etc.</li>
 * </ul>
 */
@Configuration
@ConditionalOnProperty(prefix = "mcp.tools.overlap", name = "enabled", havingValue = "true", matchIfMissing = false)
public class Tier3Batch1ToolsConfig {

    /* --------------------------------------------------------------- */
    /* Dependency Vulnerability Scanner                                */
    /* --------------------------------------------------------------- */

    @Bean
    public ToolCallback scanDependencyVulnerabilities() {
        return McpToolsConfig.tool("scan_dependency_vulnerabilities",
                "Scan dependency versions: unpinned versions, LATEST/RELEASE versions, total dependency count.",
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
                    DependencyVulnerabilityScanner analyzer = new DependencyVulnerabilityScanner();
                    DependencyVulnerabilityAnalysisResult result = analyzer.analyze(backend, mcpConfig);
                    return result.toSummary();
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    /* --------------------------------------------------------------- */
    /* License Compliance                                              */
    /* --------------------------------------------------------------- */

    @Bean
    public ToolCallback scanLicenseCompliance() {
        return McpToolsConfig.tool("scan_license_compliance",
                "Scan dependency licenses: GPL, LGPL, MIT, Apache, BSD, unknown licenses, license compliance issues.",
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
                    LicenseComplianceScanner analyzer = new LicenseComplianceScanner();
                    LicenseComplianceAnalysisResult result = analyzer.analyze(backend, mcpConfig);
                    return result.toSummary();
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    /* --------------------------------------------------------------- */
    /* Code Quality                                                    */
    /* --------------------------------------------------------------- */

    @Bean
    public ToolCallback analyzeCodeQuality() {
        return McpToolsConfig.tool("analyze_code_quality",
                "Analyze code quality: magic numbers, long parameter lists, deep nesting, large classes, method/field counts.",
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
                    CodeQualityAnalyzer analyzer = new CodeQualityAnalyzer();
                    CodeQualityAnalysisResult result = analyzer.analyze(backend, mcpConfig);
                    return result.toSummary();
                },
                McpToolsConfig::coverageGateFromArgs);
    }
}
