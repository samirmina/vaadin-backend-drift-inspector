package com.backendmcp.mcp;

import com.backendmcp.analysis.OpenApiAnalyzer;
import com.backendmcp.analysis.OpenApiDriftAnalyzer;
import com.backendmcp.analysis.OpenApiValidator;
import com.backendmcp.backend.BackendAnalyzer;
import com.backendmcp.backend.BackendModel;
import com.backendmcp.config.ConfigLoader;
import com.backendmcp.config.DriftInspectorConfig;
import com.backendmcp.model.OpenApiDriftReport;
import com.backendmcp.model.OpenApiSpec;
import com.backendmcp.vaadin.VaadinAnalyzer;
import com.backendmcp.vaadin.VaadinModel;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;

/**
 * Consolidated OpenAPI/Swagger analysis MCP tool.
 * <p>
 * Overlap isolation: overlaps with Specmatic/Swagger MCP for contract/spec workflows.
 * Disabled by default; enable with mcp.tools.overlap.enabled=true.
 * Replaces: analyze_openapi, analyze_openapi_drift, generate_openapi (from GeneratorToolsConfig)
 */
@Configuration
@ConditionalOnProperty(prefix = "mcp.tools.overlap", name = "enabled", havingValue = "true", matchIfMissing = false)
public class OpenApiConsolidatedConfig {

    @Bean
    public ToolCallback analyzeOpenApi() {
        return McpToolsConfig.tool("analyze_openapi",
                "Parse, analyze, and validate OpenAPI/Swagger specifications. Supports drift detection against Spring Boot controllers and Vaadin views.",
                OPENAPI_SCHEMA,
                args -> {
                    Path backend = Paths.get((String) args.get("backendRoot"));
                    String configFile = (String) args.getOrDefault("configFile", "drift-inspector.yaml");
                    String specFile = (String) args.getOrDefault("specFile", "");
                    boolean checkDrift = (Boolean) args.getOrDefault("checkDrift", false);
                    String vaadinRoot = (String) args.getOrDefault("vaadinRoot", "");
                    String outputFormat = (String) args.getOrDefault("outputFormat", "summary"); // summary, json, drift

                    DriftInspectorConfig config = ConfigLoader.load(Paths.get(configFile));
                    OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
                    OpenApiSpec spec;

                    if (!specFile.isEmpty()) {
                        spec = analyzer.analyze(Paths.get(specFile), config);
                    } else {
                        spec = analyzer.analyze(backend, backend, config);
                    }

                    StringBuilder sb = new StringBuilder();

                    if (outputFormat.equals("json")) {
                        try {
                            String json = new com.fasterxml.jackson.databind.ObjectMapper()
                                    .writerWithDefaultPrettyPrinter().writeValueAsString(spec);
                            sb.append(json);
                        } catch (Exception e) {
                            sb.append("JSON serialization failed: ").append(e.getMessage());
                        }
                    } else if (outputFormat.equals("drift") || checkDrift) {
                        // Drift analysis
                        if (vaadinRoot.isEmpty()) {
                            sb.append("Error: vaadinRoot required for drift analysis\n");
                        } else {
                            BackendModel backendModel = new BackendAnalyzer(backend).analyze(backend, config);
                            VaadinModel vaadinModel = new VaadinAnalyzer().analyze(Paths.get(vaadinRoot), config);
                            java.util.List<com.backendmcp.model.OpenApiDrift> drifts =
                                    new OpenApiDriftAnalyzer().analyze(backendModel, spec, vaadinModel, config);
                            OpenApiDriftReport report = OpenApiDriftReport.fromDrifts(drifts);
                            sb.append(openApiDriftSummary(report));
                        }
                    } else {
                        // Summary
                        sb.append(openApiSummary(spec));
                    }

                    if (checkDrift && !vaadinRoot.isEmpty()) {
                        // Also validate spec
                        OpenApiValidator validator = new OpenApiValidator();
                        com.backendmcp.analysis.OpenApiValidator.ValidationResult validationReport = validator.validate(spec, spec);
                        sb.append("\n=== Validation ===\n");
                        sb.append("Valid: ").append(!validationReport.hasErrors()).append("\n");
                        sb.append("Errors: ").append(validationReport.errorCount()).append("\n");
                        sb.append("Warnings: ").append(validationReport.warningCount()).append("\n");
                    }

                    return sb.toString();
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    private static String openApiSummary(OpenApiSpec spec) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== OpenAPI Analysis Report ===\n");
        sb.append("OpenAPI Version: ").append(spec.openApiVersion()).append("\n");
        sb.append("Title: ").append(spec.infoTitle()).append("\n");
        sb.append("Version: ").append(spec.infoVersion()).append("\n");
        sb.append("Total Endpoints: ").append(spec.endpoints().size()).append("\n");
        sb.append("Total Schemas: ").append(spec.schemas().size()).append("\n");
        for (var ep : spec.endpoints()) {
            sb.append("  ").append(ep.httpMethod()).append(" ").append(ep.path()).append("\n");
        }
        return sb.toString();
    }

    private static String openApiDriftSummary(OpenApiDriftReport report) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== OpenAPI Drift Analysis Report ===\n");
        sb.append("Total drifts: ").append(report.totalDrifts()).append("\n");
        sb.append("Critical: ").append(report.criticalCount()).append("\n");
        sb.append("High: ").append(report.highCount()).append("\n");
        sb.append("Medium: ").append(report.mediumCount()).append("\n");
        sb.append("Low: ").append(report.lowCount()).append("\n");
        return sb.toString();
    }

    public static final String OPENAPI_SCHEMA = """
        {
          "type": "object",
          "properties": {
            "backendRoot": { "type": "string", "description": "Path to backend source root" },
            "configFile": { "type": "string", "description": "Optional config file path (default drift-inspector.yaml)" },
            "specFile": { "type": "string", "description": "Optional specific OpenAPI spec file path" },
            "vaadinRoot": { "type": "string", "description": "Path to Vaadin source root (required for drift analysis)" },
            "checkDrift": { "type": "boolean", "description": "Enable drift analysis against Vaadin views (default: false)", "default": false },
            "outputFormat": { "type": "string", "description": "Output format: summary, json, drift (default: summary)", "default": "summary", "enum": ["summary", "json", "drift"] }
          },
          "required": ["backendRoot"]
        }""";
}