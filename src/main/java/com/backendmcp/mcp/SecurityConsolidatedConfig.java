package com.backendmcp.mcp;

import com.backendmcp.platform.TargetProject;
import com.backendmcp.security.SecurityDeepScanAnalyzer;
import com.backendmcp.security.SecurityDeepScanReport;
import com.backendmcp.security.SecurityFinding;
import com.backendmcp.security.SecurityIntentAnalyzer;
import com.backendmcp.security.SecurityIntentReport;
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
 * Consolidated Security MCP tool.
 * Replaces: security_scan, security_deep_scan
 */
@Configuration
public class SecurityConsolidatedConfig {

    @Bean
    public ToolCallback analyzeSecurity() {
        return McpToolsConfig.tool("analyze_security",
                "Run security analysis on Spring Boot backend. Supports multiple modes: intent (OWASP/Static analysis), deep (secrets, XXE, SSRF, path traversal), or both. Supports multi-module Maven/Gradle projects.",
                SECURITY_SCHEMA,
                args -> {
                    Path backendRoot = Paths.get((String) args.get("backendRoot"));
                    String configFile = (String) args.getOrDefault("configFile", "drift-inspector.yaml");
                    String mode = (String) args.getOrDefault("mode", "both"); // intent, deep, both
                    String outputFormat = (String) args.getOrDefault("outputFormat", "summary"); // summary, json, detailed
                    boolean multiModule = (Boolean) args.getOrDefault("multi_module", true);
                    
                    // Discover multi-module project
                    Optional<TargetProject> targetProject = TargetProject.discover(backendRoot);
                    List<TargetProject> projectsToAnalyze;
                    if (targetProject.isPresent() && multiModule) {
                        projectsToAnalyze = targetProject.get().allProjects();
                    } else {
                        projectsToAnalyze = List.of(new TargetProject(backendRoot, null, backendRoot.getFileName().toString(), "unknown", List.of(), Map.of(), List.of()));
                    }
                    
                    List<Map<String, Object>> allResults = new ArrayList<>();
                    
                    for (TargetProject project : projectsToAnalyze) {
                        Path projectPath = project.root();
                        StringBuilder sb = new StringBuilder();
                        sb.append("=== Security Analysis Report ===\n");
                        sb.append("Project: ").append(projectPath).append("\n");
                        sb.append("Mode: ").append(mode).append("\n\n");
                        
                        Map<String, Object> moduleResult = new java.util.LinkedHashMap<>();
                        moduleResult.put("module", project.name());
                        moduleResult.put("modulePath", projectPath.toString());
                        moduleResult.put("mode", mode);
                        
                        if (mode.equals("intent") || mode.equals("both")) {
                            SecurityIntentAnalyzer intentAnalyzer = new SecurityIntentAnalyzer(projectPath);
                            SecurityIntentReport intentReport = intentAnalyzer.analyze(projectPath);
                            StringBuilder intentSb = new StringBuilder();
                            intentSb.append("=== Security Intent Analysis ===\n");
                            intentSb.append("Total findings: ").append(intentReport.getTotalFindings()).append("\n");
                            intentSb.append("Critical: ").append(intentReport.getCriticalCount()).append("\n");
                            intentSb.append("High: ").append(intentReport.getHighCount()).append("\n");
                            intentSb.append("Medium: ").append(intentReport.getMediumCount()).append("\n");
                            intentSb.append("Low: ").append(intentReport.getLowCount()).append("\n\n");
                            for (com.backendmcp.security.SecurityFinding f : intentReport.getFindings()) {
                                intentSb.append("[").append(f.getSeverity()).append("] ")
                                        .append(f.getClassName()).append(".").append(f.getMethodName())
                                        .append(" - ").append(f.getDescription()).append("\n");
                            }
                            intentSb.append("\n");
                            moduleResult.put("intent", intentSb.toString());
                        }
                        
                        if (mode.equals("deep") || mode.equals("both")) {
                            SecurityDeepScanAnalyzer deepAnalyzer = new SecurityDeepScanAnalyzer();
                            com.backendmcp.security.SecurityDeepScanReport deepReport = deepAnalyzer.analyze(projectPath);
                            StringBuilder deepSb = new StringBuilder();
                            deepSb.append("=== Security Deep Scan ===\n");
                            deepSb.append("Total findings: ").append(deepReport.getTotalFindings()).append("\n");
                            deepSb.append("Critical: ").append(deepReport.getCriticalCount()).append("\n");
                            deepSb.append("High: ").append(deepReport.getHighCount()).append("\n");
                            deepSb.append("Medium: ").append(deepReport.getMediumCount()).append("\n");
                            deepSb.append("Low: ").append(deepReport.getLowCount()).append("\n\n");
                            for (com.backendmcp.security.SecurityFinding f : deepReport.getFindings()) {
                                deepSb.append("[").append(f.getSeverity()).append("] ")
                                        .append(f.getRuleId()).append(" - ")
                                        .append(f.getClassName()).append(": ")
                                        .append(f.getDescription()).append("\n");
                                if (outputFormat.equals("detailed")) {
                                    deepSb.append("    Recommendation: ").append(f.getRecommendation()).append("\n");
                                }
                                deepSb.append("\n");
                            }
                            moduleResult.put("deep", deepSb.toString());
                        }
                        
                        allResults.add(moduleResult);
                    }
                    
                    if (outputFormat.equals("json")) {
                        return toJson(allResults);
                    } else {
                        StringBuilder sb = new StringBuilder();
                        for (Map<String, Object> moduleResult : allResults) {
                            sb.append("=== Module: ").append(moduleResult.get("module")).append(" ===\n");
                            if (moduleResult.containsKey("intent")) {
                                sb.append(moduleResult.get("intent")).append("\n");
                            }
                            if (moduleResult.containsKey("deep")) {
                                sb.append(moduleResult.get("deep")).append("\n");
                            }
                        }
                        return sb.toString();
                    }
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

    public static final String SECURITY_SCHEMA = """
        {
          "type": "object",
          "properties": {
            "backendRoot": { "type": "string", "description": "Path to backend source root" },
            "configFile": { "type": "string", "description": "Optional config file path (default drift-inspector.yaml)" },
            "mode": { 
              "type": "string", 
              "description": "Analysis mode",
              "enum": ["intent", "deep", "both"],
              "default": "both"
            },
            "outputFormat": { "type": "string", "description": "Output format: summary, json, detailed", "enum": ["summary", "json", "detailed"], "default": "summary" },
            "multi_module": { "type": "boolean", "description": "Analyze all modules in multi-module project (default: true)", "default": true }
          },
          "required": ["backendRoot"]
        }""";
}