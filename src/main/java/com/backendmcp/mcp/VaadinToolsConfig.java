package com.backendmcp.mcp;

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
import java.util.Map;

/**
 * Vaadin frontend analysis MCP tools.
 */
@Configuration
public class VaadinToolsConfig {

    @Bean
    public ToolCallback analyzeVaadinFull() {
        return McpToolsConfig.tool("analyze_vaadin_full",
                "Comprehensive Vaadin Flow analysis: views, components, binders, grids, navigation, and security annotations.",
                McpToolsConfig.VAADIN_ONLY_SCHEMA,
                args -> {
                    Path vaadin = Paths.get((String) args.get("vaadinRoot"));
                    com.backendmcp.config.DriftInspectorConfig config = loadConfig(args);
                    VaadinModel model = new VaadinAnalyzer().analyze(vaadin, config);
                    return vaadinSummary(model);
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    @Bean
    public ToolCallback analyzeUserFlow() {
        return McpToolsConfig.tool("analyze_user_flow",
                "Analyze user navigation flows in Vaadin applications. Builds a graph of views and navigation edges. Returns Mermaid flowchart.",
                McpToolsConfig.VAADIN_ONLY_SCHEMA,
                args -> {
                    Path vaadin = Paths.get((String) args.get("vaadinRoot"));
                    com.backendmcp.config.DriftInspectorConfig config = loadConfig(args);
                    UserFlowReport report = new UserFlowAnalyzer().analyze(vaadin, config);
                    return userFlowSummary(report);
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    @Bean
    public ToolCallback analyzeNavigation() {
        return McpToolsConfig.tool("analyze_navigation",
                "Analyze Vaadin navigation, layout, theming, and interactive elements across all views.",
                McpToolsConfig.VAADIN_ONLY_SCHEMA,
                args -> {
                    Path vaadin = Paths.get((String) args.get("vaadinRoot"));
                    com.backendmcp.config.DriftInspectorConfig config = loadConfig(args);
                    NavigationAnalyzer analyzer = new NavigationAnalyzer();
                    NavigationReport report = analyzer.analyze(vaadin, config);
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
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    @Bean
    public ToolCallback analyzeVaadinLayout() {
        return McpToolsConfig.tool("analyze_vaadin_layout",
                "Analyze Vaadin views for layout and positioning issues. Detects missing alignment settings, hardcoded widths/heights, missing RTL/LTR direction support, navigation bar placement issues, icon alignment problems, and missing spacing/padding on layouts.",
                """
                {
                  "type": "object",
                  "properties": {
                    "vaadinRoot": { "type": "string", "description": "Path to Vaadin source root" },
                    "configFile": { "type": "string", "description": "Optional config file path (default drift-inspector.yaml)" }
                  },
                  "required": ["vaadinRoot"]
                }""",
                args -> {
                    Path vaadin = Paths.get((String) args.get("vaadinRoot"));
                    com.backendmcp.config.DriftInspectorConfig config = loadConfig(args);
                    VaadinLayoutReport report = new VaadinLayoutAnalyzer().analyze(vaadin, config);
                    return vaadinLayoutSummary(report);
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    @Bean
    public ToolCallback verifyVaadinStyling() {
        return McpToolsConfig.tool("verify_vaadin_styling",
                "Analyze Vaadin views for styling consistency issues. Detects hardcoded hex colors instead of theme variables, missing theme variants, hardcoded border-radius/spacing/size values, and components without CSS classes.",
                """
                {
                  "type": "object",
                  "properties": {
                    "vaadinRoot": { "type": "string", "description": "Path to Vaadin source root" },
                    "configFile": { "type": "string", "description": "Optional config file path (default drift-inspector.yaml)" }
                  },
                  "required": ["vaadinRoot"]
                }""",
                args -> {
                    Path vaadin = Paths.get((String) args.get("vaadinRoot"));
                    com.backendmcp.config.DriftInspectorConfig config = loadConfig(args);
                    VaadinStyleReport report = new VaadinStyleAnalyzer().analyze(vaadin, config);
                    return vaadinStyleSummary(report);
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    @Bean
    public ToolCallback verifyVaadinAccessibility() {
        return McpToolsConfig.tool("verify_vaadin_accessibility",
                "Analyze Vaadin views for accessibility (a11y) issues. Detects missing ARIA labels on buttons/icons, missing language direction support, icon buttons without accessible names, color-only information without text fallback, and focus order/keyboard navigation issues.",
                """
                {
                  "type": "object",
                  "properties": {
                    "vaadinRoot": { "type": "string", "description": "Path to Vaadin source root" },
                    "configFile": { "type": "string", "description": "Optional config file path (default drift-inspector.yaml)" }
                  },
                  "required": ["vaadinRoot"]
                }""",
                args -> {
                    Path vaadin = Paths.get((String) args.get("vaadinRoot"));
                    com.backendmcp.config.DriftInspectorConfig config = loadConfig(args);
                    VaadinAccessibilityReport report = new VaadinAccessibilityAnalyzer().analyze(vaadin, config);
                    return vaadinAccessibilitySummary(report);
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    @Bean
    public ToolCallback generateVaadinLayoutFix() {
        return McpToolsConfig.tool("generate_vaadin_layout_fix",
                "Generate corrected Vaadin view source code by applying fixes for layout, styling, and accessibility issues identified by analyze_vaadin_layout, verify_vaadin_styling, and verify_vaadin_accessibility. Fixes include replacing hardcoded sizes, adding alignment/direction settings, wrapping navigation components, adding ARIA labels, and pairing icons with text labels.",
                """
                {
                  "type": "object",
                  "properties": {
                    "vaadinRoot": { "type": "string", "description": "Path to Vaadin source root" },
                    "configFile": { "type": "string", "description": "Optional config file path (default drift-inspector.yaml)" }
                  },
                  "required": ["vaadinRoot"]
                }""",
                args -> {
                    Path vaadin = Paths.get((String) args.get("vaadinRoot"));
                    VaadinLayoutFixResult report = new VaadinLayoutFixer().fix(vaadin);
                    return vaadinLayoutFixResultSummary(report);
                },
                McpToolsConfig::coverageGateFromArgs);
    }


    private static com.backendmcp.config.DriftInspectorConfig loadConfig(Map<String, Object> args) {
        try {
            String configFile = (String) args.getOrDefault("configFile", "drift-inspector.yaml");
            return com.backendmcp.config.ConfigLoader.load(Paths.get(configFile));
        } catch (Exception ignored) {
            return new com.backendmcp.config.DriftInspectorConfig();
        }
    }
    private static String vaadinSummary(VaadinModel model) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== Vaadin Full Analysis Report ===\n");
        sb.append("Views: ").append(model.views().size()).append("\n");
        sb.append("Components: ").append(model.components().size()).append("\n");
        sb.append("Binders: ").append(model.binders().size()).append("\n");
        sb.append("Grids: ").append(model.grids().size()).append("\n");
        sb.append("Navigation Items: ").append(model.navigation().size()).append("\n");
        return sb.toString();
    }

    private static String userFlowSummary(UserFlowReport report) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== User Flow Analysis Report ===\n");
        sb.append("Total nodes: ").append(report.getTotalNodes()).append("\n");
        sb.append("Total edges: ").append(report.getTotalEdges()).append("\n");
        sb.append(report.toMermaid());
        return sb.toString();
    }

    private static String vaadinLayoutSummary(VaadinLayoutReport report) {
        return report.toSummary();
    }

    private static String vaadinStyleSummary(VaadinStyleReport report) {
        return report.toSummary();
    }

    private static String vaadinAccessibilitySummary(VaadinAccessibilityReport report) {
        return report.toSummary();
    }

    private static String vaadinLayoutFixResultSummary(VaadinLayoutFixResult report) {
        return report.toSummary();
    }
}
