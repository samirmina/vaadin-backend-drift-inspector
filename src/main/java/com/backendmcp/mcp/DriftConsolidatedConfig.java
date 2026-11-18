package com.backendmcp.mcp;

import com.backendmcp.backend.BackendAnalyzer;
import com.backendmcp.backend.BackendModel;
import com.backendmcp.config.ConfigLoader;
import com.backendmcp.config.DriftInspectorConfig;
import com.backendmcp.crossmodule.CrossModuleDependencyAnalyzer;
import com.backendmcp.drift.DriftDetector;
import com.backendmcp.incremental.IncrementalAnalyzer;
import com.backendmcp.model.DriftReport;
import com.backendmcp.platform.TargetProject;
import com.backendmcp.report.JsonReportGenerator;
import com.backendmcp.vaadin.VaadinAnalyzer;
import com.backendmcp.vaadin.VaadinModel;
import com.backendmcp.verification.CrossTierVerifier;
import com.backendmcp.verification.CrossTierVerificationReport;
import com.backendmcp.verification.DeadCodeDetector;
import com.backendmcp.verification.DeadCodeReport;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;
import java.util.Optional;

/**
 * Consolidated Drift detection and verification MCP tools.
 * Replaces: analyze_drift, analyze_drift_incremental, generate_json_report, 
 * verify_cross_tier, detect_dead_code
 */
@Configuration
public class DriftConsolidatedConfig {

    @Bean
    public ToolCallback analyzeDrift() {
        return McpToolsConfig.tool("analyze_drift",
                "Analyze drift between Spring Boot backend and Vaadin frontend. Supports incremental caching and multiple output formats.",
                DRIFT_SCHEMA,
                args -> {
                    Path backend = Paths.get((String) args.get("backendRoot"));
                    Path vaadin = Paths.get((String) args.get("vaadinRoot"));
                    String configFile = (String) args.getOrDefault("configFile", "drift-inspector.yaml");
                    boolean incremental = (Boolean) args.getOrDefault("incremental", false);
                    String cacheDir = (String) args.getOrDefault("cacheDir", ".drift-cache");
                    String outputFormat = (String) args.getOrDefault("outputFormat", "summary"); // summary, json, both
                    String outputFile = (String) args.getOrDefault("outputFile", "");

                    DriftInspectorConfig config = ConfigLoader.load(Paths.get(configFile));
                    DriftReport report;

                    if (incremental) {
                        try (IncrementalAnalyzer analyzer = new IncrementalAnalyzer(Paths.get(cacheDir), config)) {
                            report = analyzer.analyzeIncremental(backend, vaadin);
                        }
                    } else {
                        report = new DriftDetector(config).detect(backend, vaadin);
                    }

                    StringBuilder sb = new StringBuilder();
                    if (outputFormat.equals("json") || outputFormat.equals("both")) {
                        if (!outputFile.isEmpty()) {
                            try {
                                new JsonReportGenerator().generate(report, Paths.get(outputFile));
                                sb.append("JSON report written to: ").append(outputFile).append("\n");
                            } catch (java.io.IOException e) {
                                sb.append("Failed to write JSON report: ").append(e.getMessage()).append("\n");
                            }
                        } else {
                            // Include JSON in response
                            try {
                                String json = new com.fasterxml.jackson.databind.ObjectMapper()
                                        .writerWithDefaultPrettyPrinter().writeValueAsString(report);
                                sb.append("=== JSON Report ===\n").append(json).append("\n");
                            } catch (Exception e) {
                                sb.append("JSON serialization failed: ").append(e.getMessage()).append("\n");
                            }
                        }
                    }
                    if (outputFormat.equals("summary") || outputFormat.equals("both")) {
                        sb.append(summary(report));
                    }
                    return sb.toString();
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    @Bean
    public ToolCallback verifyCrossTier() {
        return McpToolsConfig.tool("verify_cross_tier",
                "Cross-tier verification between Spring Boot backend endpoints and Vaadin frontend views.",
                McpToolsConfig.BACKEND_VAADIN_SCHEMA,
                args -> {
                    Path backend = Paths.get((String) args.get("backendRoot"));
                    Path vaadin = Paths.get((String) args.get("vaadinRoot"));
                    String configFile = (String) args.getOrDefault("configFile", "drift-inspector.yaml");
                    DriftInspectorConfig config = ConfigLoader.load(Paths.get(configFile));
                    BackendModel backendModel = new BackendAnalyzer(backend).analyze(backend);
                    VaadinModel vaadinModel = new VaadinAnalyzer().analyze(vaadin);
                    CrossTierVerificationReport report = new CrossTierVerifier.Builder()
                            .backendModel(backendModel).vaadinModel(vaadinModel).build().verify();
                    return report.toSummary();
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    @Bean
    public ToolCallback detectDeadCode() {
        return McpToolsConfig.tool("detect_dead_code",
                "Analyze JaCoCo coverage reports to detect dead/uncovered code in target projects.",
                """
                {
                  "type": "object",
                  "properties": {
                    "projectRoot": { "type": "string", "description": "Path to target project root" },
                    "jacocoReportPath": { "type": "string", "description": "Optional custom path to jacoco.xml report" }
                  },
                  "required": ["projectRoot"]
                }""",
                args -> {
                    Path root = Paths.get((String) args.get("projectRoot"));
                    String jacocoPath = (String) args.getOrDefault("jacocoReportPath", "");
                    com.backendmcp.platform.TargetProject project =
                            com.backendmcp.platform.TargetProject.discover(root)
                                    .orElseThrow(() -> new IllegalStateException("No recognized build system at: " + root));
                    DeadCodeDetector detector;
                    if (!jacocoPath.isEmpty()) {
                        detector = new DeadCodeDetector.Builder().project(project).jacocoReportPath(Paths.get(jacocoPath)).build();
                    } else {
                        detector = new DeadCodeDetector.Builder().project(project).build();
                    }
                    DeadCodeReport report = detector.analyze();
                    return report.toSummary();
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    @Bean
    public ToolCallback analyzeModuleDrift() {
        return McpToolsConfig.tool("analyze_module_drift",
                "Analyze drift between a specific backend module and a specific Vaadin module in a multi-module project. Supports cross-module drift detection for backend module A vs Vaadin module B.",
                MODULE_DRIFT_SCHEMA,
                args -> {
                    Path projectRoot = Paths.get((String) args.get("projectRoot"));
                    String backendModuleName = (String) args.get("backendModule");
                    String vaadinModuleName = (String) args.get("vaadinModule");
                    String configFile = (String) args.getOrDefault("configFile", "drift-inspector.yaml");
                    boolean incremental = (Boolean) args.getOrDefault("incremental", false);
                    String cacheDir = (String) args.getOrDefault("cacheDir", ".drift-cache");
                    String outputFormat = (String) args.getOrDefault("outputFormat", "summary");
                    String outputFile = (String) args.getOrDefault("outputFile", "");
                    
                    Optional<TargetProject> targetProject = TargetProject.discover(projectRoot);
                    if (!targetProject.isPresent()) {
                        return toJson(Map.of(
                            "error", "Not a recognized project",
                            "projectRoot", projectRoot.toString()
                        ));
                    }
                    
                    TargetProject project = targetProject.get();
                    
                    // Find the specified backend module
                    Optional<TargetProject> backendModule = project.subModule(backendModuleName);
                    if (!backendModule.isPresent()) {
                        return toJson(Map.of(
                            "error", "Backend module not found: " + backendModuleName,
                            "availableModules", project.allProjects().stream().map(TargetProject::name).toList()
                        ));
                    }
                    
                    // Find the specified Vaadin module
                    Optional<TargetProject> vaadinModule = project.subModule(vaadinModuleName);
                    if (!vaadinModule.isPresent()) {
                        return toJson(Map.of(
                            "error", "Vaadin module not found: " + vaadinModuleName,
                            "availableModules", project.allProjects().stream().map(TargetProject::name).toList()
                        ));
                    }
                    
                    DriftInspectorConfig config = ConfigLoader.load(Paths.get(configFile));
                    DriftReport report;
                    
                    if (incremental) {
                        try (IncrementalAnalyzer analyzer = new IncrementalAnalyzer(Paths.get(cacheDir), config)) {
                            report = analyzer.analyzeIncremental(backendModule.get().root(), vaadinModule.get().root());
                        }
                    } else {
                        report = new DriftDetector(config).detect(backendModule.get().root(), vaadinModule.get().root());
                    }
                    
                    StringBuilder sb = new StringBuilder();
                    sb.append("=== Module-Level Drift Report ===\n");
                    sb.append("Backend Module: ").append(backendModuleName).append(" (").append(backendModule.get().root()).append(")\n");
                    sb.append("Vaadin Module: ").append(vaadinModuleName).append(" (").append(vaadinModule.get().root()).append(")\n\n");
                    
                    if (outputFormat.equals("json") || outputFormat.equals("both")) {
                        if (!outputFile.isEmpty()) {
                            try {
                                new JsonReportGenerator().generate(report, Paths.get(outputFile));
                                sb.append("JSON report written to: ").append(outputFile).append("\n");
                            } catch (java.io.IOException e) {
                                sb.append("Failed to write JSON report: ").append(e.getMessage()).append("\n");
                            }
                        } else {
                            try {
                                String json = new com.fasterxml.jackson.databind.ObjectMapper()
                                        .writerWithDefaultPrettyPrinter().writeValueAsString(report);
                                sb.append("=== JSON Report ===\n").append(json).append("\n");
                            } catch (Exception e) {
                                sb.append("JSON serialization failed: ").append(e.getMessage()).append("\n");
                            }
                        }
                    }
                    if (outputFormat.equals("summary") || outputFormat.equals("both")) {
                        sb.append(summary(report));
                    }
                    return sb.toString();
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    @Bean
    public ToolCallback verifyModuleCrossTier() {
        return McpToolsConfig.tool("verify_module_cross_tier",
                "Cross-tier verification between a specific backend module and a specific Vaadin module in a multi-module project.",
                MODULE_DRIFT_SCHEMA,
                args -> {
                    Path projectRoot = Paths.get((String) args.get("projectRoot"));
                    String backendModuleName = (String) args.get("backendModule");
                    String vaadinModuleName = (String) args.get("vaadinModule");
                    String configFile = (String) args.getOrDefault("configFile", "drift-inspector.yaml");
                    
                    Optional<TargetProject> targetProject = TargetProject.discover(projectRoot);
                    if (!targetProject.isPresent()) {
                        return toJson(Map.of(
                            "error", "Not a recognized project",
                            "projectRoot", projectRoot.toString()
                        ));
                    }
                    
                    TargetProject project = targetProject.get();
                    
                    Optional<TargetProject> backendModule = project.subModule(backendModuleName);
                    if (!backendModule.isPresent()) {
                        return toJson(Map.of(
                            "error", "Backend module not found: " + backendModuleName
                        ));
                    }
                    
                    Optional<TargetProject> vaadinModule = project.subModule(vaadinModuleName);
                    if (!vaadinModule.isPresent()) {
                        return toJson(Map.of(
                            "error", "Vaadin module not found: " + vaadinModuleName
                        ));
                    }
                    
                    DriftInspectorConfig config = ConfigLoader.load(Paths.get(configFile));
                    BackendModel backendModel = new BackendAnalyzer(backendModule.get().root()).analyze(backendModule.get().root());
                    VaadinModel vaadinModel = new VaadinAnalyzer().analyze(vaadinModule.get().root());
                    CrossTierVerificationReport report = new CrossTierVerifier.Builder()
                            .backendModel(backendModel).vaadinModel(vaadinModel).build().verify();
                    
                    StringBuilder sb = new StringBuilder();
                    sb.append("=== Module Cross-Tier Verification ===\n");
                    sb.append("Backend Module: ").append(backendModuleName).append("\n");
                    sb.append("Vaadin Module: ").append(vaadinModuleName).append("\n\n");
                    sb.append(report.toSummary());
                    
                    return sb.toString();
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    private static String toJson(Object obj) {
        try {
            return new com.fasterxml.jackson.databind.ObjectMapper()
                    .writerWithDefaultPrettyPrinter().writeValueAsString(obj);
        } catch (Exception e) {
            return "{\"error\": \"" + e.getMessage() + "\"}";
        }
    }

    private static String summary(com.backendmcp.model.DriftReport report) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== Drift Report ===\n");
        sb.append("Orphaned Vaadin Bindings: ").append(report.orphanedVaadinBindings().size()).append("\n");
        sb.append("Missing UI for Backend Features: ").append(report.missingUiForBackendFeatures().size()).append("\n");
        sb.append("Structural Issues: ").append(report.structuralIssues().size()).append("\n");
        sb.append("Summary: ").append(report.summary()).append("\n");
        return sb.toString();
    }

    public static final String DRIFT_SCHEMA = """
        {
          "type": "object",
          "properties": {
            "backendRoot": { "type": "string", "description": "Path to backend source root" },
            "vaadinRoot": { "type": "string", "description": "Path to Vaadin source root" },
            "configFile": { "type": "string", "description": "Optional config file path (default drift-inspector.yaml)" },
            "incremental": { "type": "boolean", "description": "Use incremental caching (default: false)", "default": false },
            "cacheDir": { "type": "string", "description": "Cache directory for incremental mode (default: .drift-cache)", "default": ".drift-cache" },
            "outputFormat": { "type": "string", "description": "Output format: summary, json, or both (default: summary)", "default": "summary", "enum": ["summary", "json", "both"] },
            "outputFile": { "type": "string", "description": "Output file path for JSON report (optional)" }
          },
          "required": ["backendRoot", "vaadinRoot"]
        }""";

    public static final String MODULE_DRIFT_SCHEMA = """
        {
          "type": "object",
          "properties": {
            "projectRoot": { "type": "string", "description": "Path to project root (parent pom.xml or settings.gradle)" },
            "backendModule": { "type": "string", "description": "Name of backend module (e.g., module-a)" },
            "vaadinModule": { "type": "string", "description": "Name of Vaadin module (e.g., module-b)" },
            "configFile": { "type": "string", "description": "Optional config file path (default drift-inspector.yaml)" },
            "incremental": { "type": "boolean", "description": "Use incremental caching (default: false)", "default": false },
            "cacheDir": { "type": "string", "description": "Cache directory for incremental mode (default: .drift-cache)", "default": ".drift-cache" },
            "outputFormat": { "type": "string", "description": "Output format: summary, json, or both (default: summary)", "default": "summary", "enum": ["summary", "json", "both"] },
            "outputFile": { "type": "string", "description": "Output file path for JSON report (optional)" }
          },
          "required": ["projectRoot", "backendModule", "vaadinModule"]
        }""";
}