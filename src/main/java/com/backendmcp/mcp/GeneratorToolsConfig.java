package com.backendmcp.mcp;

import com.backendmcp.generator.ControllerGenerator;
import com.backendmcp.generator.EntityGenerator;
import com.backendmcp.generator.OpenApiGenerator;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;

/**
 * Code generation MCP tools.
 * <p>
 * Overlap isolation: generate_openapi overlaps with Swagger/Specmatic OpenAPI workflows.
 * That tool is disabled by default; core Java/Vaadin generators remain enabled.
 */
@Configuration
public class GeneratorToolsConfig {

    @Bean
    public ToolCallback generateController() {
        return McpToolsConfig.tool("generate_controller",
                "Generate Spring MVC controller source files for Vaadin views that lack corresponding backend endpoints. Helps close cross-tier mapping gaps identified by verify_cross_tier.",
                """
                {
                  "type": "object",
                  "properties": {
                    "backendRoot": { "type": "string", "description": "Path to backend source root" },
                    "vaadinRoot": { "type": "string", "description": "Path to Vaadin source root" },
                    "outputDir": { "type": "string", "description": "Directory to write generated controller files" }
                  },
                  "required": ["backendRoot", "vaadinRoot"]
                }""",
                args -> {
                    Path backend = Paths.get((String) args.get("backendRoot"));
                    Path vaadin = Paths.get((String) args.get("vaadinRoot"));
                    Path outputDir = args.containsKey("outputDir")
                            ? Paths.get((String) args.get("outputDir"))
                            : null;
                    ControllerGenerator.GenerationResult result =
                            ControllerGenerator.generate(backend, vaadin, outputDir);
                    try {
                        return new com.fasterxml.jackson.databind.ObjectMapper()
                                .writerWithDefaultPrettyPrinter().writeValueAsString(
                                        Map.of(
                                                "schemaVersion", result.schemaVersion(),
                                                "success", result.success,
                                                "generatedFiles", result.generatedFiles,
                                                "skippedViews", result.skippedViews,
                                                "errors", result.errors
                                        ));
                    } catch (Exception e) {
                        return McpToolsConfig.errorJson("TOOL_EXECUTION_ERROR", e.getMessage());
                    }
                });
    }

    @Bean
    public ToolCallback generateEntity() {
        return McpToolsConfig.tool("generate_entity",
                "Generate JPA entity classes and Spring Data repository interfaces from Vaadin binder bean types. Helps close Gap 2 (missing JPA entities, repositories, DTOs).",
                """
                {
                  "type": "object",
                  "properties": {
                    "vaadinRoot": { "type": "string", "description": "Path to Vaadin source root" },
                    "outputDir": { "type": "string", "description": "Directory to write generated entity and repository files" }
                  },
                  "required": ["vaadinRoot"]
                }""",
                args -> {
                    Path vaadin = Paths.get((String) args.get("vaadinRoot"));
                    Path outputDir = args.containsKey("outputDir")
                            ? Paths.get((String) args.get("outputDir"))
                            : null;
                    EntityGenerator.GenerationResult result =
                            EntityGenerator.generate(vaadin, outputDir);
                    try {
                        return new com.fasterxml.jackson.databind.ObjectMapper()
                                .writerWithDefaultPrettyPrinter().writeValueAsString(
                                        Map.of(
                                                "schemaVersion", result.schemaVersion(),
                                                "success", result.success,
                                                "generatedFiles", result.generatedFiles,
                                                "errors", result.errors
                                        ));
                    } catch (Exception e) {
                        return McpToolsConfig.errorJson("TOOL_EXECUTION_ERROR", e.getMessage());
                    }
                });
    }

    @Bean
    @ConditionalOnProperty(prefix = "mcp.tools.overlap", name = "enabled", havingValue = "true", matchIfMissing = false)
    public ToolCallback generateOpenApi() {
        return McpToolsConfig.tool("generate_openapi",
                "Generate an OpenAPI 3.0 specification from Spring Boot controller annotations. Scans controllers for endpoint mappings and produces a YAML/OpenAPI document.",
                """
                {
                  "type": "object",
                  "properties": {
                    "backendRoot": { "type": "string", "description": "Path to backend source root" },
                    "outputFile": { "type": "string", "description": "Path to write the OpenAPI YAML file" }
                  },
                  "required": ["backendRoot"]
                }""",
                args -> {
                    Path backend = Paths.get((String) args.get("backendRoot"));
                    Path outputFile = args.containsKey("outputFile")
                            ? Paths.get((String) args.get("outputFile"))
                            : null;
                    OpenApiGenerator.GenerationResult result =
                            OpenApiGenerator.generate(backend, outputFile);
                    try {
                        return new com.fasterxml.jackson.databind.ObjectMapper()
                                .writerWithDefaultPrettyPrinter().writeValueAsString(
                                        Map.of(
                                                "success", result.success,
                                                "outputFile", result.outputFile,
                                                "endpointCount", result.endpointCount,
                                                "errors", result.errors
                                        ));
                    } catch (Exception e) {
                        return McpToolsConfig.errorJson("TOOL_EXECUTION_ERROR", e.getMessage());
                    }
                });
    }
}
