package com.backendmcp.mcp;

import com.backendmcp.archunit.ArchUnitAnalyzer;
import com.backendmcp.platform.TargetProject;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Consolidated ArchUnit architecture governance MCP tool.
 * Replaces: analyze_archunit, analyze_archunit_transaction, analyze_archunit_security,
 * analyze_archunit_repository, analyze_archunit_architecture
 */
@Configuration
public class ArchUnitConsolidatedConfig {

    @Bean
    public ToolCallback analyzeArchitecture() {
        return McpToolsConfig.tool("analyze_architecture",
                "Run ArchUnit architecture rules against a target project. Supports filtering by rule category. Supports multi-module Maven/Gradle projects.",
                ARCHITECTURE_SCHEMA,
                args -> {
                    Path projectRoot = Paths.get((String) args.get("projectRoot"));
                    String category = (String) args.getOrDefault("category", "");
                    boolean includeAll = (Boolean) args.getOrDefault("includeAll", category.isEmpty());
                    boolean multiModule = (Boolean) args.getOrDefault("multi_module", true);
                    
                    // Discover multi-module project
                    Optional<TargetProject> targetProject = TargetProject.discover(projectRoot);
                    List<TargetProject> projectsToAnalyze;
                    if (targetProject.isPresent() && multiModule) {
                        projectsToAnalyze = targetProject.get().allProjects();
                    } else {
                        projectsToAnalyze = List.of(new TargetProject(projectRoot, null, projectRoot.getFileName().toString(), "unknown", List.of(), Map.of(), List.of()));
                    }
                    
                    List<Map<String, Object>> allResults = new ArrayList<>();
                    
                    for (TargetProject project : projectsToAnalyze) {
                        Path modulePath = project.root();
                        ArchUnitAnalyzer analyzer = new ArchUnitAnalyzer();
                        ArchUnitAnalyzer.ArchUnitResult result;
                        
                        if (includeAll) {
                            result = analyzer.analyze(modulePath);
                        } else {
                            result = analyzer.analyzeCategory(modulePath, category);
                        }
                        
                        allResults.add(Map.of(
                            "module", project.name(),
                            "modulePath", modulePath.toString(),
                            "category", category.isEmpty() ? "all" : category,
                            "result", analyzer.toSummary(result)
                        ));
                    }
                    
                    return toJson(Map.of("modules", allResults));
                },
                McpToolsConfig::coverageGateFromArgs);
    }
    
    private String toJson(Object obj) {
        try {
            return new com.fasterxml.jackson.databind.ObjectMapper()
                    .writerWithDefaultPrettyPrinter().writeValueAsString(obj);
        } catch (Exception e) {
            return "{\"error\": \"" + e.getMessage() + "\"}";
        }
    }

    public static final String ARCHITECTURE_SCHEMA = """
        {
          "type": "object",
          "properties": {
            "projectRoot": { "type": "string", "description": "Path to project root" },
            "category": { 
              "type": "string", 
              "description": "Rule category to run: architecture, transaction, security, repository, or empty for all",
              "enum": ["", "architecture", "transaction", "security", "repository"]
            },
            "includeAll": { "type": "boolean", "description": "Run all categories (default: true when category is empty)" },
            "multi_module": { "type": "boolean", "description": "Analyze all modules in multi-module project (default: true)", "default": true }
          },
          "required": ["projectRoot"]
        }""";
}