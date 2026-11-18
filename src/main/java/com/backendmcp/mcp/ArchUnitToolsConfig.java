package com.backendmcp.mcp;

import com.backendmcp.archunit.ArchUnitAnalyzer;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;

/**
 * ArchUnit architecture governance MCP tools.
 */
@Configuration
public class ArchUnitToolsConfig {

    @Bean
    public ToolCallback analyzeArchUnit() {
        return McpToolsConfig.tool("analyze_archunit",
                "Run all ArchUnit architecture rules against a target project.",
                McpToolsConfig.PROJECT_SCHEMA,
                args -> archUnit(args, null),
                McpToolsConfig::coverageGateFromArgs);
    }

    @Bean
    public ToolCallback analyzeArchUnitTransaction() {
        return McpToolsConfig.tool("analyze_archunit_transaction",
                "Check transaction enforcement rules.",
                McpToolsConfig.PROJECT_SCHEMA,
                args -> archUnit(args, "transaction"),
                McpToolsConfig::coverageGateFromArgs);
    }

    @Bean
    public ToolCallback analyzeArchUnitSecurity() {
        return McpToolsConfig.tool("analyze_archunit_security",
                "Check security authorization rules.",
                McpToolsConfig.PROJECT_SCHEMA,
                args -> archUnit(args, "security"),
                McpToolsConfig::coverageGateFromArgs);
    }

    @Bean
    public ToolCallback analyzeArchUnitRepository() {
        return McpToolsConfig.tool("analyze_archunit_repository",
                "Check repository query optimization rules.",
                McpToolsConfig.PROJECT_SCHEMA,
                args -> archUnit(args, "repository"),
                McpToolsConfig::coverageGateFromArgs);
    }

    @Bean
    public ToolCallback analyzeArchUnitArchitecture() {
        return McpToolsConfig.tool("analyze_archunit_architecture",
                "Check architecture governance rules.",
                McpToolsConfig.PROJECT_SCHEMA,
                args -> archUnit(args, "architecture"),
                McpToolsConfig::coverageGateFromArgs);
    }

    private String archUnit(Map<String, Object> args, String category) {
        Path root = Paths.get((String) args.get("projectRoot"));
        ArchUnitAnalyzer analyzer = new ArchUnitAnalyzer();
        ArchUnitAnalyzer.ArchUnitResult result;
        if (category == null) result = analyzer.analyze(root);
        else result = analyzer.analyzeCategory(root, category);
        return analyzer.toSummary(result);
    }
}
