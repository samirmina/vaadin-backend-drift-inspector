package com.backendmcp.mcp;

import com.backendmcp.generator.ControllerGenerator;
import com.backendmcp.generator.EntityGenerator;
import com.backendmcp.generator.OpenApiGenerator;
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
 * Consolidated Code Generation MCP tool.
 * Replaces: generate_controller, generate_entity, generate_openapi
 */
@Configuration
public class GeneratorConsolidatedConfig {

    @Bean
    public ToolCallback generateArtifact() {
        return McpToolsConfig.tool("generate_artifact",
                "Generate code artifacts from Vaadin views and Spring Boot controllers. Supports multiple artifact types. Supports multi-module Maven/Gradle projects.",
                GENERATE_ARTIFACT_SCHEMA,
                args -> {
                    String type = (String) args.get("type");
                    Path outputDir = args.containsKey("outputDir")
                            ? Paths.get((String) args.get("outputDir"))
                            : null;
                    boolean multiModule = (Boolean) args.getOrDefault("multi_module", true);
                    
                    List<Map<String, Object>> allResults = new ArrayList<>();
                    
                    switch (type) {
                        case "controller": {
                            Path backendRoot = Paths.get((String) args.get("backendRoot"));
                            Path vaadinRoot = Paths.get((String) args.get("vaadinRoot"));
                            
                            // Discover multi-module projects
                            Optional<TargetProject> backendProjectOpt = TargetProject.discover(backendRoot);
                            Optional<TargetProject> vaadinProjectOpt = TargetProject.discover(vaadinRoot);
                            
                            List<TargetProject> backendProjects = (backendProjectOpt.isPresent() && multiModule) 
                                ? backendProjectOpt.get().allProjects() 
                                : List.of(new TargetProject(backendRoot, null, backendRoot.getFileName().toString(), "unknown", List.of(), Map.of(), List.of()));
                            
                            List<TargetProject> vaadinProjects = (vaadinProjectOpt.isPresent() && multiModule) 
                                ? vaadinProjectOpt.get().allProjects() 
                                : List.of(new TargetProject(vaadinRoot, null, vaadinRoot.getFileName().toString(), "unknown", List.of(), Map.of(), List.of()));
                            
                            // Match modules by name
                            for (TargetProject bp : backendProjects) {
                                String moduleName = bp.name();
                                Optional<TargetProject> matchingVaadin = vaadinProjects.stream()
                                    .filter(v -> v.name().equals(moduleName))
                                    .findFirst();
                                
                                Path vaadinPath = matchingVaadin.map(TargetProject::root).orElse(vaadinRoot);
                                ControllerGenerator.GenerationResult cResult =
                                        ControllerGenerator.generate(bp.root(), vaadinPath, outputDir);
                                allResults.add(Map.of(
                                    "module", moduleName,
                                    "modulePath", bp.root().toString(),
                                    "vaadinPath", vaadinPath.toString(),
                                    "success", cResult.success,
                                    "type", "controller",
                                    "generatedFiles", cResult.generatedFiles,
                                    "skippedViews", cResult.skippedViews,
                                    "errors", cResult.errors
                                ));
                            }
                            break;
                        }
                        case "entity": {
                            Path vaadinRoot = Paths.get((String) args.get("vaadinRoot"));
                            
                            Optional<TargetProject> vaadinProjectOpt = TargetProject.discover(vaadinRoot);
                            List<TargetProject> vaadinProjects = (vaadinProjectOpt.isPresent() && multiModule) 
                                ? vaadinProjectOpt.get().allProjects() 
                                : List.of(new TargetProject(vaadinRoot, null, vaadinRoot.getFileName().toString(), "unknown", List.of(), Map.of(), List.of()));
                            
                            for (TargetProject vp : vaadinProjects) {
                                String moduleName = vp.name();
                                EntityGenerator.GenerationResult eResult =
                                        EntityGenerator.generate(vp.root(), outputDir);
                                allResults.add(Map.of(
                                    "module", moduleName,
                                    "modulePath", vp.root().toString(),
                                    "success", eResult.success,
                                    "type", "entity",
                                    "generatedFiles", eResult.generatedFiles,
                                    "errors", eResult.errors
                                ));
                            }
                            break;
                        }
                        case "openapi": {
                            Path backendRoot = Paths.get((String) args.get("backendRoot"));
                            Path outputFile = args.containsKey("outputFile")
                                    ? Paths.get((String) args.get("outputFile"))
                                    : null;
                            
                            Optional<TargetProject> backendProjectOpt = TargetProject.discover(backendRoot);
                            List<TargetProject> backendProjects = (backendProjectOpt.isPresent() && multiModule) 
                                ? backendProjectOpt.get().allProjects() 
                                : List.of(new TargetProject(backendRoot, null, backendRoot.getFileName().toString(), "unknown", List.of(), Map.of(), List.of()));
                            
                            for (TargetProject bp : backendProjects) {
                                String moduleName = bp.name();
                                OpenApiGenerator.GenerationResult oResult =
                                        OpenApiGenerator.generate(bp.root(), outputFile);
                                allResults.add(Map.of(
                                    "module", moduleName,
                                    "modulePath", bp.root().toString(),
                                    "success", oResult.success,
                                    "type", "openapi",
                                    "outputFile", oResult.outputFile,
                                    "endpointCount", oResult.endpointCount,
                                    "errors", oResult.errors
                                ));
                            }
                            break;
                        }
                        default:
                            allResults.add(Map.of("error", "Unknown type: " + type));
                    }
                    
                    return toJson(Map.of("modules", allResults));
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    private String toJson(Map<String, Object> map) {
        try {
            return new com.fasterxml.jackson.databind.ObjectMapper()
                    .writerWithDefaultPrettyPrinter().writeValueAsString(map);
        } catch (Exception e) {
            return "{\"error\": \"" + e.getMessage() + "\"}";
        }
    }

    public static final String GENERATE_ARTIFACT_SCHEMA = """
        {
          "type": "object",
          "properties": {
            "type": { 
              "type": "string", 
              "description": "Artifact type to generate",
              "enum": ["controller", "entity", "openapi"]
            },
            "backendRoot": { "type": "string", "description": "Path to backend source root (required for controller, openapi)" },
            "vaadinRoot": { "type": "string", "description": "Path to Vaadin source root (required for controller, entity)" },
            "outputDir": { "type": "string", "description": "Directory to write generated files (optional)" },
            "outputFile": { "type": "string", "description": "Output file path for OpenAPI spec (optional)" },
            "multi_module": { "type": "boolean", "description": "Generate for all modules in multi-module project (default: true)", "default": true }
          },
          "required": ["type"]
        }""";
}