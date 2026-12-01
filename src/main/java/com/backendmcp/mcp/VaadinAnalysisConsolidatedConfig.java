package com.backendmcp.mcp;

import com.backendmcp.config.ConfigLoader;
import com.backendmcp.config.DriftInspectorConfig;
import com.backendmcp.platform.TargetProject;
import com.backendmcp.vaadin.NavigationAnalyzer;
import com.backendmcp.vaadin.NavigationReport;
import com.backendmcp.vaadin.UserFlowAnalyzer;
import com.backendmcp.vaadin.UserFlowReport;
import com.backendmcp.vaadin.VaadinAccessibilityAnalyzer;
import com.backendmcp.vaadin.VaadinAccessibilityReport;
import com.backendmcp.vaadin.VaadinAnalyzer;
import com.backendmcp.vaadin.VaadinLayoutAnalyzer;
import com.backendmcp.vaadin.VaadinLayoutFixResult;
import com.backendmcp.vaadin.VaadinLayoutReport;
import com.backendmcp.vaadin.VaadinLayoutFixer;
import com.backendmcp.vaadin.VaadinModel;
import com.backendmcp.vaadin.VaadinStyleAnalyzer;
import com.backendmcp.vaadin.VaadinStyleReport;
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
 * Consolidated Vaadin Analysis MCP tool.
 * Replaces: analyze_vaadin_full, analyze_user_flow, analyze_navigation,
 * analyze_vaadin_layout, verify_vaadin_styling, verify_vaadin_accessibility,
 * generate_vaadin_layout_fix
 */
@Configuration
public class VaadinAnalysisConsolidatedConfig {

@Bean
    public ToolCallback analyzeVaadin() {
        return McpToolsConfig.tool("analyze_vaadin",
                "Comprehensive Vaadin Flow analysis. Supports multiple analysis modes: full, user_flow, navigation, layout, styling, accessibility. Supports multi-module Maven/Gradle projects.",
                VAADIN_ANALYSIS_SCHEMA,
                args -> {
                    Path vaadinRoot = Paths.get((String) args.get("vaadinRoot"));
                    String mode = (String) args.getOrDefault("mode", "full"); // full, user_flow, navigation, layout, styling, accessibility
                    String configFile = (String) args.getOrDefault("configFile", "drift-inspector.yaml");
                    String outputFormat = (String) args.getOrDefault("outputFormat", "summary"); // summary, mermaid, json
                    boolean multiModule = (Boolean) args.getOrDefault("multi_module", true);
                    
                    List<Map<String, Object>> allResults = new ArrayList<>();
                    
                    // Discover multi-module project
                    Optional<TargetProject> targetProject = TargetProject.discover(vaadinRoot);
                    if (targetProject.isPresent() && multiModule) {
                        List<TargetProject> allProjects = targetProject.get().allProjects();
                        for (TargetProject module : allProjects) {
                            allResults.add(analyzeVaadinModule(module.root(), mode, outputFormat, configFile));
                        }
                    } else {
                        allResults.add(analyzeVaadinModule(vaadinRoot, mode, outputFormat, configFile));
                    }
                    
                    return toJson(Map.of("modules", allResults));
                },
                McpToolsConfig::coverageGateFromArgs);
    }
    
    private Map<String, Object> analyzeVaadinModule(Path vaadinRoot, String mode, String outputFormat, String configFile) {
        DriftInspectorConfig config = ConfigLoader.load(Paths.get(configFile));
        StringBuilder sb = new StringBuilder();
        
        switch (mode) {
            case "full": {
                VaadinModel model = new VaadinAnalyzer().analyze(vaadinRoot, config);
                sb.append(vaadinSummary(model));
                break;
            }
            case "user_flow": {
                UserFlowReport report = new UserFlowAnalyzer().analyze(vaadinRoot, config);
                if (outputFormat.equals("mermaid")) {
                    sb.append(report.toMermaid());
                } else {
                    sb.append(userFlowSummary(report));
                }
                break;
            }
            case "navigation": {
                NavigationReport report = new NavigationAnalyzer().analyze(vaadinRoot, config);
                sb.append(navigationSummary(report));
                break;
            }
            case "layout": {
                VaadinLayoutReport report = new VaadinLayoutAnalyzer().analyze(vaadinRoot, config);
                sb.append(report.toSummary());
                break;
            }
            case "styling": {
                VaadinStyleReport report = new VaadinStyleAnalyzer().analyze(vaadinRoot, config);
                sb.append(report.toSummary());
                break;
            }
            case "accessibility": {
                VaadinAccessibilityReport report = new VaadinAccessibilityAnalyzer().analyze(vaadinRoot, config);
                sb.append(report.toSummary());
                break;
            }
            default:
                sb.append("{\"error\": \"Unknown mode: ").append(mode).append("\"}");
        }
        
        return Map.of(
            "module", vaadinRoot.getFileName().toString(),
            "modulePath", vaadinRoot.toString(),
            "mode", mode,
            "result", sb.toString()
        );
    }

@Bean
    public ToolCallback verifyVaadin() {
        return McpToolsConfig.tool("verify_vaadin",
                "Verify Vaadin views for styling, accessibility, and layout issues. Can also generate fixes. Supports multi-module Maven/Gradle projects.",
                VAADIN_VERIFY_SCHEMA,
                args -> {
                    Path vaadinRoot = Paths.get((String) args.get("vaadinRoot"));
                    String check = (String) args.getOrDefault("check", "all"); // styling, accessibility, layout_fix, all
                    String configFile = (String) args.getOrDefault("configFile", "drift-inspector.yaml");
                    boolean multiModule = (Boolean) args.getOrDefault("multi_module", true);
                    
                    List<Map<String, Object>> allResults = new ArrayList<>();
                    
                    // Discover multi-module project
                    Optional<TargetProject> targetProject = TargetProject.discover(vaadinRoot);
                    if (targetProject.isPresent() && multiModule) {
                        List<TargetProject> allProjects = targetProject.get().allProjects();
                        for (TargetProject module : allProjects) {
                            allResults.add(verifyVaadinModule(module.root(), check, configFile));
                        }
                    } else {
                        allResults.add(verifyVaadinModule(vaadinRoot, check, configFile));
                    }
                    
                    return toJson(Map.of("modules", allResults));
                },
                McpToolsConfig::coverageGateFromArgs);
    }
    
    private Map<String, Object> verifyVaadinModule(Path vaadinRoot, String check, String configFile) {
        DriftInspectorConfig config = ConfigLoader.load(Paths.get(configFile));
        StringBuilder sb = new StringBuilder();
        
        switch (check) {
            case "styling": {
                VaadinStyleReport report = new VaadinStyleAnalyzer().analyze(vaadinRoot, config);
                sb.append(report.toSummary());
                break;
            }
            case "accessibility": {
                VaadinAccessibilityReport report = new VaadinAccessibilityAnalyzer().analyze(vaadinRoot, config);
                sb.append(report.toSummary());
                break;
            }
            case "layout_fix": {
                VaadinLayoutFixResult report = new VaadinLayoutFixer().fix(vaadinRoot);
                sb.append(report.toSummary());
                break;
            }
            case "all": {
                VaadinStyleReport styleReport = new VaadinStyleAnalyzer().analyze(vaadinRoot, config);
                VaadinAccessibilityReport a11yReport = new VaadinAccessibilityAnalyzer().analyze(vaadinRoot, config);
                VaadinLayoutFixResult fixReport = new VaadinLayoutFixer().fix(vaadinRoot);

                sb.append("=== Styling Verification ===\n").append(styleReport.toSummary()).append("\n\n");
                sb.append("=== Accessibility Verification ===\n").append(a11yReport.toSummary()).append("\n\n");
                sb.append("=== Layout Fix Suggestions ===\n").append(fixReport.toSummary());
                break;
            }
            default:
                sb.append("{\"error\": \"Unknown check: ").append(check).append("\"}");
        }
        
        return Map.of(
            "module", vaadinRoot.getFileName().toString(),
            "modulePath", vaadinRoot.toString(),
            "check", check,
            "result", sb.toString()
        );
    }

    private String toJson(Object obj) { return McpToolsConfig.serialize(obj); }

    private static String vaadinSummary(com.backendmcp.vaadin.VaadinModel model) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== Vaadin Full Analysis Report ===\n");
        sb.append("Views: ").append(model.views().size()).append("\n");
        sb.append("Components: ").append(model.components().size()).append("\n");
        sb.append("Binders: ").append(model.binders().size()).append("\n");
        sb.append("Grids: ").append(model.grids().size()).append("\n");
        sb.append("Navigation Items: ").append(model.navigation().size()).append("\n");
        return sb.toString();
    }

    private static String userFlowSummary(com.backendmcp.vaadin.UserFlowReport report) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== User Flow Analysis Report ===\n");
        sb.append("Total nodes: ").append(report.getTotalNodes()).append("\n");
        sb.append("Total edges: ").append(report.getTotalEdges()).append("\n");
        sb.append(report.toMermaid());
        return sb.toString();
    }

    private static String navigationSummary(com.backendmcp.vaadin.NavigationReport report) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== Navigation Analysis Report ===\n");
        sb.append("Total pages: ").append(report.getTotalPages()).append("\n");
        sb.append("Pages with navigation: ").append(report.getPagesWithNavigation()).append("\n");
        sb.append("Pages with professional layout: ").append(report.getPagesWithProfessionalLayout()).append("\n");
        sb.append("Pages with responsive layout: ").append(report.getPagesWithResponsiveLayout()).append("\n");
        sb.append("Pages with theming: ").append(report.getPagesWithTheming()).append("\n");
        sb.append("Total interactive elements: ").append(report.getTotalInteractiveElements()).append("\n");
        sb.append("Total navigation components: ").append(report.getTotalNavigationComponents()).append("\n");
        return sb.toString();
    }

    public static final String VAADIN_ANALYSIS_SCHEMA = """
        {
          "type": "object",
          "properties": {
            "vaadinRoot": { "type": "string", "description": "Path to Vaadin source root" },
            "mode": { 
              "type": "string", 
              "description": "Analysis mode",
              "enum": ["full", "user_flow", "navigation", "layout", "styling", "accessibility"],
              "default": "full"
            },
            "configFile": { "type": "string", "description": "Optional config file path (default drift-inspector.yaml)" },
            "outputFormat": { "type": "string", "description": "Output format: summary, mermaid, json (default: summary)", "enum": ["summary", "mermaid", "json"], "default": "summary" },
            "multi_module": { "type": "boolean", "description": "Analyze all modules in multi-module project (default: true)", "default": true }
          },
          "required": ["vaadinRoot"]
        }""";

    public static final String VAADIN_VERIFY_SCHEMA = """
        {
          "type": "object",
          "properties": {
            "vaadinRoot": { "type": "string", "description": "Path to Vaadin source root" },
            "check": { 
              "type": "string", 
              "description": "Verification type",
              "enum": ["styling", "accessibility", "layout_fix", "all"],
              "default": "all"
            },
            "configFile": { "type": "string", "description": "Optional config file path (default drift-inspector.yaml)" },
            "multi_module": { "type": "boolean", "description": "Analyze all modules in multi-module project (default: true)", "default": true }
          },
          "required": ["vaadinRoot"]
        }""";
}