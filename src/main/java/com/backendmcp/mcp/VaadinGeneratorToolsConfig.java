package com.backendmcp.mcp;

import com.backendmcp.vaadin.generator.VaadinAccessibilityFixer;
import com.backendmcp.vaadin.generator.VaadinComponentGenerator;
import com.backendmcp.vaadin.generator.VaadinLayoutSystemGenerator;
import com.backendmcp.vaadin.generator.VaadinNavigationGenerator;
import com.backendmcp.vaadin.generator.VaadinResponsiveSystemGenerator;
import com.backendmcp.vaadin.generator.VaadinThemeGenerator;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;

/**
 * Vaadin UI generation MCP tools.
 * <p>
 * Registers tools for generating professional-grade Vaadin user interfaces
 * as pure Java source code:
 * <ul>
 *   <li>{@code generate_vaadin_theme} — design tokens, theme annotation, component styles</li>
 *   <li>{@code generate_vaadin_layout_system} — AppLayout, PageContainer, cards, tables, forms, dialogs</li>
 *   <li>{@code generate_vaadin_navigation} — MainView, NavigationRegistry from backend endpoints</li>
 *   <li>{@code generate_vaadin_components} — EntityGrid, EntityForm, EntityDetailView from DTOs</li>
 *   <li>{@code generate_vaadin_accessibility_fixes} — a11y remediation as Java source</li>
 *   <li>{@code generate_vaadin_responsive_system} — breakpoint-aware layouts in pure Java</li>
 * </ul>
 */
@Configuration
public class VaadinGeneratorToolsConfig {

    @Bean
    public ToolCallback generateVaadinTheme() {
        return McpToolsConfig.tool("generate_vaadin_theme",
                "Generate a complete Vaadin theme as Java source classes: custom @Theme annotation extending Lumo, design tokens (colors, typography, spacing, borders, shadows), component style utility classes, and dark mode variant. All output is pure Java — no CSS files required.",
                """
                {
                  "type": "object",
                  "properties": {
                    "vaadinRoot": { "type": "string", "description": "Path to Vaadin source root" },
                    "outputDir": { "type": "string", "description": "Directory to write generated theme files" }
                  },
                  "required": ["vaadinRoot"]
                }""",
                args -> {
                    Path vaadinRoot = Paths.get((String) args.get("vaadinRoot"));
                    Path outputDir = args.containsKey("outputDir")
                            ? Paths.get((String) args.get("outputDir"))
                            : null;
                    VaadinThemeGenerator.GenerationResult result =
                            VaadinThemeGenerator.generate(vaadinRoot, outputDir);
                    return formatResult(result);
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    @Bean
    public ToolCallback generateVaadinLayoutSystem() {
        return McpToolsConfig.tool("generate_vaadin_layout_system",
                "Generate reusable Vaadin layout component classes: AppLayout shell with drawer/navbar/footer, PageContainer, SectionCard, DataTable, FormPanel, and ModalDialog. All output is pure Java — no CSS required.",
                """
                {
                  "type": "object",
                  "properties": {
                    "vaadinRoot": { "type": "string", "description": "Path to Vaadin source root" },
                    "outputDir": { "type": "string", "description": "Directory to write generated layout files" }
                  },
                  "required": ["vaadinRoot"]
                }""",
                args -> {
                    Path vaadinRoot = Paths.get((String) args.get("vaadinRoot"));
                    Path outputDir = args.containsKey("outputDir")
                            ? Paths.get((String) args.get("outputDir"))
                            : null;
                    VaadinLayoutSystemGenerator.GenerationResult result =
                            VaadinLayoutSystemGenerator.generate(vaadinRoot, outputDir);
                    return formatResult(result);
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    @Bean
    public ToolCallback generateVaadinNavigation() {
        return McpToolsConfig.tool("generate_vaadin_navigation",
                "Generate Vaadin navigation structure from backend endpoints and existing Vaadin views: MainView with AppLayout drawer, NavigationRegistry mapping routes to view classes, and menu items derived from backend controller endpoints.",
                """
                {
                  "type": "object",
                  "properties": {
                    "vaadinRoot": { "type": "string", "description": "Path to Vaadin source root" },
                    "backendRoot": { "type": "string", "description": "Optional path to backend source root for endpoint-derived navigation" }
                  },
                  "required": ["vaadinRoot"]
                }""",
                args -> {
                    Path vaadinRoot = Paths.get((String) args.get("vaadinRoot"));
                    Path backendRoot = args.containsKey("backendRoot")
                            ? Paths.get((String) args.get("backendRoot"))
                            : null;
                    VaadinNavigationGenerator.GenerationResult result =
                            VaadinNavigationGenerator.generate(vaadinRoot, backendRoot);
                    return formatResult(result);
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    @Bean
    public ToolCallback generateVaadinComponents() {
        return McpToolsConfig.tool("generate_vaadin_components",
                "Generate domain-specific Vaadin component classes from backend model analysis: EntityGrid, EntityForm, and EntityDetailView for each DTO/entity, with Binder configuration connecting Vaadin fields to backend data.",
                """
                {
                  "type": "object",
                  "properties": {
                    "vaadinRoot": { "type": "string", "description": "Path to Vaadin source root" },
                    "backendRoot": { "type": "string", "description": "Path to backend source root" },
                    "outputDir": { "type": "string", "description": "Directory to write generated component files" }
                  },
                  "required": ["vaadinRoot", "backendRoot"]
                }""",
                args -> {
                    Path vaadinRoot = Paths.get((String) args.get("vaadinRoot"));
                    Path backendRoot = Paths.get((String) args.get("backendRoot"));
                    Path outputDir = args.containsKey("outputDir")
                            ? Paths.get((String) args.get("outputDir"))
                            : null;
                    VaadinComponentGenerator.GenerationResult result =
                            VaadinComponentGenerator.generate(vaadinRoot, backendRoot, outputDir);
                    return formatResult(result);
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    @Bean
    public ToolCallback generateVaadinAccessibilityFixes() {
        return McpToolsConfig.tool("generate_vaadin_accessibility_fixes",
                "Generate accessibility remediation as Vaadin Java source code: setAriaLabel on buttons/icons, setAriaDescribedBy on form fields, keyboard navigation order, focus indicators, and screen reader live regions. Walks Vaadin view files and writes corrected source.",
                """
                {
                  "type": "object",
                  "properties": {
                    "vaadinRoot": { "type": "string", "description": "Path to Vaadin source root" },
                    "outputDir": { "type": "string", "description": "Directory to write accessibility-fixed view files" }
                  },
                  "required": ["vaadinRoot"]
                }""",
                args -> {
                    Path vaadinRoot = Paths.get((String) args.get("vaadinRoot"));
                    Path outputDir = args.containsKey("outputDir")
                            ? Paths.get((String) args.get("outputDir"))
                            : null;
                    VaadinAccessibilityFixer.GenerationResult result =
                            VaadinAccessibilityFixer.generate(vaadinRoot, outputDir);
                    return formatResult(result);
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    @Bean
    public ToolCallback generateVaadinResponsiveSystem() {
        return McpToolsConfig.tool("generate_vaadin_responsive_system",
                "Generate responsive layout system for Vaadin: breakpoint detection using WebBrowser API, ResponsiveLayout with mobile/desktop switching, BreakpointAwareComponent show/hide logic, MobileFirstLayout, and BreakpointService. All breakpoint logic is pure Java — no CSS media queries.",
                """
                {
                  "type": "object",
                  "properties": {
                    "vaadinRoot": { "type": "string", "description": "Path to Vaadin source root" },
                    "outputDir": { "type": "string", "description": "Directory to write generated responsive layout files" }
                  },
                  "required": ["vaadinRoot"]
                }""",
                args -> {
                    Path vaadinRoot = Paths.get((String) args.get("vaadinRoot"));
                    Path outputDir = args.containsKey("outputDir")
                            ? Paths.get((String) args.get("outputDir"))
                            : null;
                    VaadinResponsiveSystemGenerator.GenerationResult result =
                            VaadinResponsiveSystemGenerator.generate(vaadinRoot, outputDir);
                    return formatResult(result);
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    private static String formatResult(Object result) {
        try {
            return new com.fasterxml.jackson.databind.ObjectMapper()
                    .writerWithDefaultPrettyPrinter().writeValueAsString(result);
        } catch (Exception e) {
            return McpToolsConfig.errorJson("TOOL_EXECUTION_ERROR", e.getMessage());
        }
    }
}
