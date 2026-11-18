package com.backendmcp.mcp.prompts;

import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Registers MCP {@code prompts/*} capabilities so clients can discover and use
 * templated prompts, similar to Google Workspace MCP's document-summary prompts
 * or GitHub MCP's code-review prompts.
 * <p>
 * Each prompt template has a name, description, optional arguments, and a body
 * template with {@code {placeholder}} variables that clients fill in.
 */
@Configuration
public class PromptsConfig {

    @Bean
    public Map<String, PromptTemplate> promptTemplates() {
        Map<String, PromptTemplate> templates = new LinkedHashMap<>();

        templates.put("analyze-drift",
                new PromptTemplate(
                        "analyze-drift",
                        "Analyze drift between a Spring Boot backend and a Vaadin frontend. " +
                                "Reports orphaned bindings, missing UI features, and structural issues.",
                        List.of(
                                new PromptArgument("backendRoot", "Path to the backend source root", true),
                                new PromptArgument("vaadinRoot", "Path to the Vaadin source root", true),
                                new PromptArgument("configFile", "Optional config file path (default drift-inspector.yaml)", false)
                        ),
                        "Analyze the drift between the Spring Boot backend at {backendRoot} " +
                                "and the Vaadin frontend at {vaadinRoot}. " +
                                "Use the analyze_drift tool with config file {configFile}. " +
                                "Report any orphaned Vaadin bindings, missing UI for backend features, " +
                                "and structural issues found."
                ));

        templates.put("security-review",
                new PromptTemplate(
                        "security-review",
                        "Run a security review on a Spring Boot backend and summarize critical findings.",
                        List.of(
                                new PromptArgument("backendRoot", "Path to the backend source root", true)
                        ),
                        "Run a security intent analysis on the Spring Boot backend at {backendRoot}. " +
                                "Use the security_scan tool and summarize all Critical and High findings. " +
                                "For each finding, include the class, method, severity, and description."
                ));

        templates.put("openapi-drift-review",
                new PromptTemplate(
                        "openapi-drift-review",
                        "Review OpenAPI drift between Spring Boot controllers, the OpenAPI spec, and Vaadin views.",
                        List.of(
                                new PromptArgument("backendRoot", "Path to the backend source root", true),
                                new PromptArgument("vaadinRoot", "Path to the Vaadin source root", true)
                        ),
                        "Compare the Spring Boot backend at {backendRoot} against its OpenAPI spec " +
                                "and the Vaadin frontend at {vaadinRoot}. " +
                                "Use the analyze_openapi_drift tool and report all Critical and High drifts, " +
                                "including missing endpoints, method mismatches, and security gaps."
                ));

        templates.put("architecture-review",
                new PromptTemplate(
                        "architecture-review",
                        "Run ArchUnit architecture governance rules on a Java project.",
                        List.of(
                                new PromptArgument("projectRoot", "Path to the project root", true),
                                new PromptArgument("category", "Rule category: transaction, security, repository, architecture, or all", false)
                        ),
                        "Run ArchUnit architecture rules on the project at {projectRoot}. " +
                                "Use the analyze_archunit tool (optionally filtered by category {category}). " +
                                "Report all violations with severity, rule, and location."
                ));

        templates.put("dead-code-scan",
                new PromptTemplate(
                        "dead-code-scan",
                        "Scan a Java project for dead/uncovered code using JaCoCo coverage data.",
                        List.of(
                                new PromptArgument("projectRoot", "Path to the project root", true),
                                new PromptArgument("jacocoReportPath", "Optional custom path to jacoco.xml report", false)
                        ),
                        "Detect dead code in the project at {projectRoot} using JaCoCo coverage data. " +
                                "Use the detect_dead_code tool (with optional jacocoReportPath {jacocoReportPath}). " +
                                "Report all classes, methods, and lines with zero coverage."
                ));

        return templates;
    }

    public record PromptTemplate(String name, String description,
                                 List<PromptArgument> arguments, String bodyTemplate) {
    }

    public record PromptArgument(String name, String description, boolean required) {
    }
}
