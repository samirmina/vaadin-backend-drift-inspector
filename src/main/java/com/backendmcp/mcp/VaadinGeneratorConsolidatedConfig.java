package com.backendmcp.mcp;

import com.backendmcp.platform.TargetProject;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Consolidated Vaadin Generation MCP tool.
 * Replaces: generate_vaadin_theme, generate_vaadin_layout_system, generate_vaadin_navigation,
 * generate_vaadin_components, generate_vaadin_accessibility_fixes, generate_vaadin_responsive_system
 */
@Configuration
public class VaadinGeneratorConsolidatedConfig {

    @Bean
    public ToolCallback generateVaadin() {
        return McpToolsConfig.tool("generate_vaadin",
                "Generate professional-grade Vaadin UI artifacts as pure Java source code. Supports multiple artifact types. Supports multi-module Maven/Gradle projects.",
                VAADIN_GENERATE_SCHEMA,
                args -> {
                    String type = (String) args.get("type"); // theme, layout_system, navigation, components, accessibility_fixes, responsive_system
                    Path vaadinRoot = Paths.get((String) args.get("vaadinRoot"));
                    Path outputDir = args.containsKey("outputDir")
                            ? Paths.get((String) args.get("outputDir"))
                            : null;
                    boolean multiModule = (Boolean) args.getOrDefault("multi_module", true);
                    
                    List<Map<String, Object>> allResults = new ArrayList<>();
                    
                    // Discover multi-module project
                    Optional<TargetProject> targetProject = TargetProject.discover(vaadinRoot);
                    if (targetProject.isPresent() && multiModule) {
                        List<TargetProject> allProjects = targetProject.get().allProjects();
                        for (TargetProject module : allProjects) {
                            allResults.add(generateVaadinModule(module.root(), type, outputDir, args));
                        }
                    } else {
                        allResults.add(generateVaadinModule(vaadinRoot, type, outputDir, args));
                    }
                    
                    return formatResult(Map.of("modules", allResults));
                },
                McpToolsConfig::coverageGateFromArgs);
    }
    
    private Map<String, Object> generateVaadinModule(Path vaadinRoot, String type, Path outputDir, Map<String, Object> args) {
        try {
            switch (type) {
                case "theme": {
                    VaadinThemeGenerator.GenerationResult result =
                            VaadinThemeGenerator.generate(vaadinRoot, outputDir);
                    return Map.of("module", vaadinRoot.getFileName().toString(),
                            "modulePath", vaadinRoot.toString(),
                            "type", "theme", "success", result.success,
                            "generatedFiles", result.generatedFiles, "errors", result.errors);
                }
                case "layout_system": {
                    VaadinLayoutSystemGenerator.GenerationResult result =
                            VaadinLayoutSystemGenerator.generate(vaadinRoot, outputDir);
                    return Map.of("module", vaadinRoot.getFileName().toString(),
                            "modulePath", vaadinRoot.toString(),
                            "type", "layout_system", "success", result.success,
                            "generatedFiles", result.generatedFiles, "errors", result.errors);
                }
                case "navigation": {
                    Path backendRoot = args.containsKey("backendRoot")
                            ? Paths.get((String) args.get("backendRoot"))
                            : null;
                    com.backendmcp.vaadin.generator.VaadinNavigationGenerator.GenerationResult result =
                            VaadinNavigationGenerator.generate(vaadinRoot, backendRoot);
                    return Map.of("module", vaadinRoot.getFileName().toString(),
                            "modulePath", vaadinRoot.toString(),
                            "type", "navigation", "success", result.success,
                            "generatedFiles", result.generatedFiles, "errors", result.errors);
                }
                case "components": {
                    Object backendRootArg = args.get("backendRoot");
                    if (backendRootArg == null || String.valueOf(backendRootArg).isBlank()) {
                        return Map.of("module", vaadinRoot.getFileName().toString(),
                                "modulePath", vaadinRoot.toString(),
                                "type", "components", "success", false,
                                "error", "backendRoot is required for components generation");
                    }
                    Path backendRoot = Paths.get(String.valueOf(backendRootArg));
                    com.backendmcp.vaadin.generator.VaadinComponentGenerator.GenerationResult result =
                            VaadinComponentGenerator.generate(vaadinRoot, backendRoot, outputDir);
                    return Map.of("module", vaadinRoot.getFileName().toString(),
                            "modulePath", vaadinRoot.toString(),
                            "type", "components", "success", result.success,
                            "generatedFiles", result.generatedFiles, "errors", result.errors);
                }
                case "accessibility_fixes": {
                    VaadinAccessibilityFixer.GenerationResult result =
                            VaadinAccessibilityFixer.generate(vaadinRoot, outputDir);
                    return Map.of("module", vaadinRoot.getFileName().toString(),
                            "modulePath", vaadinRoot.toString(),
                            "type", "accessibility_fixes", "success", result.success,
                            "generatedFiles", result.generatedFiles, "errors", result.errors);
                }
                case "responsive_system": {
                    VaadinResponsiveSystemGenerator.GenerationResult result =
                            VaadinResponsiveSystemGenerator.generate(vaadinRoot, outputDir);
                    return Map.of("module", vaadinRoot.getFileName().toString(),
                            "modulePath", vaadinRoot.toString(),
                            "type", "responsive_system", "success", result.success,
                            "generatedFiles", result.generatedFiles, "errors", result.errors);
                }
                default:
                    return Map.of("error", "Unknown type: " + type);
            }
        } catch (Exception e) {
            return Map.of("error", e.getMessage());
        }
    }

    private static String formatResult(Map<String, Object> map) {
        try {
            return new com.fasterxml.jackson.databind.ObjectMapper()
                    .writerWithDefaultPrettyPrinter().writeValueAsString(map);
        } catch (Exception e) {
            return McpToolsConfig.errorJson("TOOL_EXECUTION_ERROR", e.getMessage());
        }
    }

    public static final String VAADIN_GENERATE_SCHEMA = """
        {
          "type": "object",
          "properties": {
            "type": { 
              "type": "string", 
              "description": "Artifact type to generate",
              "enum": ["theme", "layout_system", "navigation", "components", "accessibility_fixes", "responsive_system"]
            },
            "vaadinRoot": { "type": "string", "description": "Path to Vaadin source root" },
            "backendRoot": { "type": "string", "description": "Path to backend source root (required for navigation, components)" },
            "outputDir": { "type": "string", "description": "Directory to write generated files (optional)" },
            "multi_module": { "type": "boolean", "description": "Generate for all modules in multi-module project (default: true)", "default": true }
          },
          "required": ["type", "vaadinRoot"]
        }""";
}