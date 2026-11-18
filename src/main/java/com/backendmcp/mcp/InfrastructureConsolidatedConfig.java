package com.backendmcp.mcp;

import com.backendmcp.agent.ParallelModuleAnalyzer;
import com.backendmcp.config.ConfigLoader;
import com.backendmcp.config.ConfigValidator;
import com.backendmcp.config.DriftInspectorConfig;
import com.backendmcp.capability.CapabilityMapAnalyzer;
import com.backendmcp.capability.CapabilityMapReport;
import com.backendmcp.crossmodule.CrossModuleDependencyAnalyzer;
import com.backendmcp.drift.DriftDetector;
import com.backendmcp.incremental.CacheManager;
import com.backendmcp.model.DriftReport;
import com.backendmcp.platform.BuildResult;
import com.backendmcp.platform.PlatformAnalyzer;
import com.backendmcp.platform.PlatformAnalysisResult;
import com.backendmcp.platform.ProjectBuilder;
import com.backendmcp.platform.TargetProject;
import com.backendmcp.security.SecurityIntentAnalyzer;
import com.backendmcp.security.SecurityIntentReport;
import com.backendmcp.spring.SpringBeanAnalyzer;
import com.backendmcp.spring.SpringConfigValidator;
import com.backendmcp.tracing.TracingRunner;
import com.backendmcp.ui.VaadinUITester;
import com.backendmcp.ui.VaadinUITestResult;
import com.backendmcp.vaadin.VaadinAnalyzer;
import com.backendmcp.vaadin.VaadinModel;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Consolidated Infrastructure MCP tools.
 * Replaces: validate_config, cache_stats, cache_clear, analyze_platform,
 * build_project, test_project, collect_coverage, trace_runtime, trace_runtime_jar, test_vaadin_ui
 * 
 * Consolidated into: config, cache, trace, platform, build_and_test, test_vaadin_ui
 */
@Configuration
public class InfrastructureConsolidatedConfig {

    @Bean
    public ToolCallback config() {
        return McpToolsConfig.tool("config",
                "Validate, view, or manage drift-inspector.yaml and application.properties configuration files. Supports multi-module Maven/Gradle projects.",
                CONFIG_SCHEMA,
                args -> {
                    String action = (String) args.getOrDefault("action", "validate"); // validate, view
                    Path projectRoot = Paths.get((String) args.get("projectRoot"));
                    String configFile = (String) args.getOrDefault("configFile", null);
                    Path configPath = configFile != null ? Paths.get(configFile) : null;
                    boolean multiModule = (Boolean) args.getOrDefault("multi_module", true);
                    
                    List<Map<String, Object>> allResults = new ArrayList<>();
                    
                    // Discover multi-module project
                    Optional<TargetProject> targetProject = TargetProject.discover(projectRoot);
                    List<TargetProject> projectsToAnalyze;
                    if (targetProject.isPresent() && multiModule) {
                        projectsToAnalyze = targetProject.get().allProjects();
                    } else {
                        projectsToAnalyze = List.of(new TargetProject(projectRoot, null, projectRoot.getFileName().toString(), "unknown", List.of(), Map.of(), List.of()));
                    }
                    
                    for (TargetProject project : projectsToAnalyze) {
                        Path projectPath = project.root();
                        
                        if (action.equals("validate")) {
                            ConfigValidator.ValidationResult result = ConfigValidator.validate(projectPath, configPath);
                            try {
                                allResults.add(Map.of(
                                    "module", project.name(),
                                    "modulePath", projectPath.toString(),
                                    "result", new com.fasterxml.jackson.databind.ObjectMapper()
                                            .writerWithDefaultPrettyPrinter().writeValueAsString(result.toMap())
                                ));
                            } catch (Exception e) {
                                allResults.add(Map.of(
                                    "module", project.name(),
                                    "modulePath", projectPath.toString(),
                                    "error", "Failed to serialize result: " + e.getMessage()
                                ));
                            }
                        } else if (action.equals("view")) {
                            // View config content
                            Path actualConfig = configPath != null ? configPath : projectPath.resolve("drift-inspector.yaml");
                            if (java.nio.file.Files.exists(actualConfig)) {
                                try {
                                    allResults.add(Map.of(
                                        "module", project.name(),
                                        "modulePath", projectPath.toString(),
                                        "result", java.nio.file.Files.readString(actualConfig)
                                    ));
                                } catch (java.io.IOException e) {
                                    allResults.add(Map.of(
                                        "module", project.name(),
                                        "modulePath", projectPath.toString(),
                                        "error", "Failed to read config: " + e.getMessage()
                                    ));
                                }
                            } else {
                                allResults.add(Map.of(
                                    "module", project.name(),
                                    "modulePath", projectPath.toString(),
                                    "error", "Config file not found: " + actualConfig
                                ));
                            }
                        } else {
                            allResults.add(Map.of(
                                "module", project.name(),
                                "modulePath", projectPath.toString(),
                                "error", "Unknown action: " + action
                            ));
                        }
                    }
                    
                    return toJson(Map.of("modules", allResults));
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    @Bean
    public ToolCallback cache() {
        return McpToolsConfig.tool("cache",
                "Manage the MapDB incremental analysis cache: stats, clear, or validate.",
                CACHE_SCHEMA,
                args -> {
                    String action = (String) args.getOrDefault("action", "stats"); // stats, clear, validate
                    String cacheDirStr = (String) args.getOrDefault("cacheDir", ".drift-cache");
                    Path cacheDir = Paths.get(cacheDirStr);

                    try {
                        switch (action) {
                            case "stats":
                                CacheManager.CacheStats stats = CacheManager.stats(cacheDir);
                                return new com.fasterxml.jackson.databind.ObjectMapper()
                                        .writerWithDefaultPrettyPrinter().writeValueAsString(stats.toMap());
                            case "clear":
                                CacheManager.CacheClearResult result = CacheManager.clear(cacheDir);
                                return new com.fasterxml.jackson.databind.ObjectMapper()
                                        .writerWithDefaultPrettyPrinter().writeValueAsString(result.toMap());
                            case "validate":
                                // Check cache integrity
                                boolean valid = java.nio.file.Files.exists(cacheDir.resolve("cache.db"));
                                return "{\"valid\": " + valid + ", \"cacheDir\": \"" + cacheDir + "\"}";
                            default:
                                return "{\"error\": \"Unknown action: " + action + "\"}";
                        }
                    } catch (Exception e) {
                        return "{\"error\": \"" + e.getMessage() + "\"}";
                    }
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    @Bean
    public ToolCallback trace() {
        return McpToolsConfig.tool("trace",
                "Run application or JAR with tracing agent attached. Captures method call traces with timing and exception data.",
                TRACE_SCHEMA,
                args -> {
                    String target = (String) args.get("target"); // project or jar
                    String outputFile = (String) args.getOrDefault("outputFile", "");
                    @SuppressWarnings("unchecked")
                    List<String> jvmArgs = (List<String>) args.getOrDefault("jvmArgs", List.of());
                    Integer timeout = (Integer) args.getOrDefault("timeoutMinutes", 10);

                    TracingRunner.Builder builder = new TracingRunner.Builder()
                            .agentJar(Paths.get((String) args.get("agentJar")))
                            .outputFile(outputFile.isEmpty() ? null : Paths.get(outputFile))
                            .jvmArgs(jvmArgs)
                            .timeout(java.time.Duration.ofMinutes(timeout));

                    if (target.equals("project")) {
                        Path projectRoot = Paths.get((String) args.get("projectRoot"));
                        String mainClass = (String) args.get("mainClass");
                        builder.targetProjectRoot(projectRoot);
                        BuildResult result = builder.build().runWithTracing(mainClass);
                        return buildSummary(null, result) + "\nTrace output: "
                                + (outputFile.isEmpty() ? projectRoot.resolve("tracing-output.jsonl") : Paths.get(outputFile));
                    } else if (target.equals("jar")) {
                        Path fatJar = Paths.get((String) args.get("fatJar"));
                        builder.targetProjectRoot(fatJar.getParent());
                        BuildResult result = builder.build().runWithTracingAndJar(fatJar);
                        return buildSummary(null, result) + "\nTrace output: "
                                + (outputFile.isEmpty() ? fatJar.getParent().resolve("tracing-output.jsonl") : Paths.get(outputFile));
                    }
                    return "{\"error\": \"Unknown target: " + target + "\"}";
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    @Bean
    public ToolCallback platform() {
        return McpToolsConfig.tool("platform",
                "Full platform analysis: builds backend/Vaadin projects, runs tests, executes all analyzers, and collects coverage data. Supports multi-module Maven/Gradle projects.",
                PLATFORM_SCHEMA,
                args -> {
                    Path backendRoot = Paths.get((String) args.get("backendRoot"));
                    String configFile = (String) args.getOrDefault("configFile", "drift-inspector.yaml");
                    String vaadin = (String) args.getOrDefault("vaadinRoot", "");
                    String openApiSpec = (String) args.getOrDefault("openApiSpec", "");
                    Integer timeout = (Integer) args.getOrDefault("timeoutMinutes", 10);
                    boolean multiModule = (Boolean) args.getOrDefault("multi_module", true);
                    
                    // Discover multi-module project for backend
                    Optional<TargetProject> backendProjectOpt = TargetProject.discover(backendRoot);
                    List<TargetProject> backendProjects;
                    if (backendProjectOpt.isPresent() && multiModule) {
                        backendProjects = backendProjectOpt.get().allProjects();
                    } else {
                        backendProjects = List.of(new TargetProject(backendRoot, null, backendRoot.getFileName().toString(), "unknown", List.of(), Map.of(), List.of()));
                    }
                    
                    // Discover multi-module project for vaadin
                    List<TargetProject> vaadinProjects = List.of();
                    if (!vaadin.isEmpty()) {
                        Path vaadinRoot = Paths.get(vaadin);
                        Optional<TargetProject> vaadinProject = TargetProject.discover(vaadinRoot);
                        if (vaadinProject.isPresent() && multiModule) {
                            vaadinProjects = vaadinProject.get().allProjects();
                        } else {
                            vaadinProjects = List.of(new TargetProject(vaadinRoot, null, vaadinRoot.getFileName().toString(), "unknown", List.of(), Map.of(), List.of()));
                        }
                    }
                    
                    List<Map<String, Object>> allResults = new ArrayList<>();
                    
                    // Match backend and vaadin modules by name
                    for (TargetProject bp : backendProjects) {
                        String moduleName = bp.name();
                        Optional<TargetProject> matchingVaadin = vaadinProjects.stream()
                            .filter(v -> v.name().equals(moduleName))
                            .findFirst();
                        
                        Path vaadinPath = matchingVaadin.map(TargetProject::root).orElse(vaadin.isEmpty() ? null : Paths.get(vaadin));
                        DriftInspectorConfig config = ConfigLoader.load(Paths.get(configFile));
                        PlatformAnalyzer.Builder builder = PlatformAnalyzer.forBackend(bp.root());
                        if (vaadinPath != null) builder.vaadinRoot(vaadinPath);
                        if (!openApiSpec.isEmpty()) builder.openApiSpec(Paths.get(openApiSpec));
                        builder.timeout(java.time.Duration.ofMinutes(timeout));
                        PlatformAnalysisResult result = builder.build().analyze();
                        
                        StringBuilder sb = new StringBuilder();
                        sb.append("=== Platform Analysis Result ===\n");
                        sb.append("Success: ").append(result.success()).append("\n");
                        sb.append("Duration: ").append(result.duration().toMillis()).append(" ms\n");
                        if (result.errorMessage() != null) sb.append("Error: ").append(result.errorMessage()).append("\n");
                        sb.append("Results collected:\n");
                        result.results().forEach((k, v) -> sb.append("  ").append(k).append(": ").append(v.getClass().getSimpleName()).append("\n"));
                        
                        allResults.add(Map.of(
                            "module", moduleName,
                            "modulePath", bp.root().toString(),
                            "vaadinPath", vaadinPath != null ? vaadinPath.toString() : "",
                            "success", result.success(),
                            "duration", result.duration().toMillis(),
                            "results", result.results().keySet()
                        ));
                    }
                    
                    return toJson(Map.of("modules", allResults));
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    @Bean
    public ToolCallback buildAndTest() {
        return McpToolsConfig.tool("build_and_test",
                "Build and/or test a target project (Maven or Gradle). Supports clean, compile, test, and coverage phases. Supports multi-module Maven/Gradle projects.",
                BUILD_TEST_SCHEMA,
                args -> {
                    Path projectRoot = Paths.get((String) args.get("projectRoot"));
                    String phase = (String) args.getOrDefault("phase", "compile"); // clean, compile, test, coverage, all
                    boolean cleanFirst = (Boolean) args.getOrDefault("cleanFirst", false);
                    boolean multiModule = (Boolean) args.getOrDefault("multi_module", true);
                    
                    // Discover multi-module project
                    Optional<TargetProject> targetProject = TargetProject.discover(projectRoot);
                    List<TargetProject> projectsToBuild;
                    if (targetProject.isPresent() && multiModule) {
                        projectsToBuild = targetProject.get().allProjects();
                    } else {
                        projectsToBuild = List.of(new TargetProject(projectRoot, null, projectRoot.getFileName().toString(), "unknown", List.of(), Map.of(), List.of()));
                    }
                    
                    List<Map<String, Object>> allResults = new ArrayList<>();
                    
                    for (TargetProject project : projectsToBuild) {
                        Path modulePath = project.root();
                        ProjectBuilder builder = new ProjectBuilder(modulePath, project.buildSystem());
                        
                        BuildResult result;
                        switch (phase) {
                            case "clean":
                                result = builder.cleanCompile();
                                break;
                            case "compile":
                                result = cleanFirst ? builder.cleanCompile() : builder.compile();
                                break;
                            case "test":
                                result = builder.test();
                                break;
                            case "coverage":
                                result = builder.test(); // Coverage collected during test
                                break;
                            case "all":
                                BuildResult compileResult = cleanFirst ? builder.cleanCompile() : builder.compile();
                                if (!compileResult.success()) {
                                    allResults.add(Map.of(
                                        "module", project.name(),
                                        "modulePath", modulePath.toString(),
                                        "phase", "compile",
                                        "result", buildSummary(project, compileResult)
                                    ));
                                    continue;
                                }
                                result = builder.test();
                                break;
                            default:
                                allResults.add(Map.of(
                                    "module", project.name(),
                                    "modulePath", modulePath.toString(),
                                    "error", "Unknown phase: " + phase
                                ));
                                continue;
                        }
                        
                        allResults.add(Map.of(
                            "module", project.name(),
                            "modulePath", modulePath.toString(),
                            "phase", phase,
                            "result", buildSummary(project, result)
                        ));
                    }
                    
                    return toJson(Map.of("modules", allResults));
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    @Bean
    public ToolCallback testVaadinUI() {
        return McpToolsConfig.tool("test_vaadin_ui",
                "Run Playwright-based smoke tests against a running Vaadin application.",
                """
                {
                  "type": "object",
                  "properties": {
                    "baseUrl": { "type": "string", "description": "Base URL of running Vaadin application" },
                    "headless": { "type": "boolean", "description": "Run browser headless (default true)" },
                    "timeoutSeconds": { "type": "integer", "description": "Test timeout in seconds (default 30)" },
                    "browserArgs": { "type": "array", "items": { "type": "string" }, "description": "Additional browser arguments" }
                  },
                  "required": ["baseUrl"]
                }""",
                args -> {
                    String baseUrl = (String) args.get("baseUrl");
                    Boolean headless = (Boolean) args.getOrDefault("headless", true);
                    Integer timeout = (Integer) args.getOrDefault("timeoutSeconds", 30);
                    @SuppressWarnings("unchecked")
                    List<String> browserArgs = (List<String>) args.getOrDefault("browserArgs", List.of());
                    VaadinUITester tester = new VaadinUITester.Builder()
                            .baseUrl(baseUrl)
                            .headless(headless)
                            .timeout(java.time.Duration.ofSeconds(timeout))
                            .browserArgs(browserArgs)
                            .build();
                    VaadinUITestResult result = tester.runSmokeTests();
                    return result.toSummary();
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    private static String buildSummary(TargetProject project, BuildResult result) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== Result ===\n");
        if (project != null) {
            sb.append("Project: ").append(project.name()).append(" (").append(project.buildSystem()).append(")\n");
        }
        sb.append("Success: ").append(result.success()).append("\n");
        sb.append("Exit code: ").append(result.exitCode()).append("\n");
        sb.append("Duration: ").append(result.duration().toMillis()).append(" ms\n");
        if (!result.success()) sb.append("Error: ").append(result.stderr()).append("\n");
        return sb.toString();
    }

    private String toJson(Object obj) {
        try {
            return new com.fasterxml.jackson.databind.ObjectMapper()
                    .writerWithDefaultPrettyPrinter().writeValueAsString(obj);
        } catch (Exception e) {
            return "{\"error\": \"" + e.getMessage() + "\"}";
        }
    }

    public static final String CONFIG_SCHEMA = """
        {
          "type": "object",
          "properties": {
            "projectRoot": { "type": "string", "description": "Path to project root" },
            "configFile": { "type": "string", "description": "Optional config file path (default drift-inspector.yaml)" },
            "action": { "type": "string", "description": "Action: validate, view (default: validate)", "enum": ["validate", "view"], "default": "validate" },
            "multi_module": { "type": "boolean", "description": "Analyze all modules in multi-module project (default: true)", "default": true }
          },
          "required": ["projectRoot"]
        }""";

    public static final String CACHE_SCHEMA = """
        {
          "type": "object",
          "properties": {
            "cacheDir": { "type": "string", "description": "Path to cache directory (default .drift-cache)", "default": ".drift-cache" },
            "action": { "type": "string", "description": "Action: stats, clear, validate (default: stats)", "enum": ["stats", "clear", "validate"], "default": "stats" },
            "multi_module": { "type": "boolean", "description": "Analyze all modules in multi-module project (default: true)", "default": true }
          },
          "required": []
        }""";

    public static final String TRACE_SCHEMA = """
        {
          "type": "object",
          "properties": {
            "target": { "type": "string", "description": "Target type: project or jar", "enum": ["project", "jar"] },
            "projectRoot": { "type": "string", "description": "Path to target project root (for project target)" },
            "mainClass": { "type": "string", "description": "Main class to run (for project target)" },
            "fatJar": { "type": "string", "description": "Path to fat JAR (for jar target)" },
            "agentJar": { "type": "string", "description": "Path to tracing agent JAR" },
            "outputFile": { "type": "string", "description": "Output file for trace data" },
            "jvmArgs": { "type": "array", "items": { "type": "string" }, "description": "Additional JVM arguments" },
            "timeoutMinutes": { "type": "integer", "description": "Execution timeout in minutes (default 10)", "default": 10 },
            "multi_module": { "type": "boolean", "description": "Analyze all modules in multi-module project (default: true)", "default": true }
          },
          "required": ["target", "agentJar"]
        }""";

    public static final String PLATFORM_SCHEMA = """
        {
          "type": "object",
          "properties": {
            "backendRoot": { "type": "string", "description": "Path to backend source root" },
            "vaadinRoot": { "type": "string", "description": "Path to Vaadin source root" },
            "openApiSpec": { "type": "string", "description": "Optional OpenAPI spec file path" },
            "configFile": { "type": "string", "description": "Optional config file path (default drift-inspector.yaml)" },
            "timeoutMinutes": { "type": "integer", "description": "Build/test timeout in minutes (default 10)", "default": 10 },
            "multi_module": { "type": "boolean", "description": "Analyze all modules in multi-module project (default: true)", "default": true }
          },
          "required": ["backendRoot"]
        }""";

    @Bean
    public ToolCallback analyzeCrossModuleDependencies() {
        return McpToolsConfig.tool("analyze_cross_module_dependencies",
                "Analyze cross-module dependencies in a multi-module Maven/Gradle project. Detects inter-module class dependencies, module coupling (afferent/efferent), instability metrics, and module-level circular dependencies.",
                CROSS_MODULE_DEP_SCHEMA,
                args -> {
                    Path projectRoot = Paths.get((String) args.get("projectRoot"));
                    boolean multiModule = (Boolean) args.getOrDefault("multi_module", true);
                    
                    Optional<TargetProject> targetProject = TargetProject.discover(projectRoot);
                    if (!targetProject.isPresent() || !multiModule) {
                        return toJson(Map.of(
                            "error", "Not a multi-module project or multi_module=false",
                            "projectRoot", projectRoot.toString()
                        ));
                    }
                    
                    CrossModuleDependencyAnalyzer analyzer = new CrossModuleDependencyAnalyzer(projectRoot);
                    CrossModuleDependencyAnalyzer.CrossModuleDependencyReport report = analyzer.analyze(targetProject.get());
                    
                    return toJson(report);
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    @Bean
    public ToolCallback analyzeModuleCapabilityMap() {
        return McpToolsConfig.tool("analyze_module_capability_map",
                "Analyze capability maps for all modules in a multi-module project. Produces per-module C4 diagrams and an aggregated cross-module view with shared entity relationships.",
                MODULE_CAPABILITY_MAP_SCHEMA,
                args -> {
                    Path projectRoot = Paths.get((String) args.get("projectRoot"));
                    boolean multiModule = (Boolean) args.getOrDefault("multi_module", true);
                    String outputFormat = (String) args.getOrDefault("outputFormat", "summary"); // summary, mermaid, json
                    
                    Optional<TargetProject> targetProject = TargetProject.discover(projectRoot);
                    if (!targetProject.isPresent() || !multiModule) {
                        return toJson(Map.of(
                            "error", "Not a multi-module project or multi_module=false",
                            "projectRoot", projectRoot.toString()
                        ));
                    }
                    
                    CapabilityMapAnalyzer analyzer = new CapabilityMapAnalyzer(projectRoot, projectRoot);
                    CapabilityMapAnalyzer.ModuleCapabilityMapReport report = analyzer.analyzeMultiModule(targetProject.get());
                    
                    StringBuilder sb = new StringBuilder();
                    sb.append("=== Module Capability Map Report ===\n\n");
                    
                    // Per-module summaries
                    for (Map.Entry<String, CapabilityMapReport> entry : report.moduleReports().entrySet()) {
                        String moduleName = entry.getKey();
                        CapabilityMapReport moduleReport = entry.getValue();
                        
                        sb.append("--- Module: ").append(moduleName).append(" ---\n");
                        sb.append("Components: ").append(moduleReport.components().size()).append("\n");
                        sb.append("Relationships: ").append(moduleReport.relationships().size()).append("\n\n");
                    }
                    
                    // Aggregated report summary
                    sb.append("--- Aggregated View ---\n");
                    sb.append("Total Components: ").append(report.aggregatedReport().components().size()).append("\n");
                    sb.append("Total Relationships: ").append(report.aggregatedReport().relationships().size()).append("\n");
                    
                    // Cross-module dependencies
                    sb.append("\n--- Cross-Module Dependencies ---\n");
                    CrossModuleDependencyAnalyzer.CrossModuleDependencyReport crossModule = report.crossModuleReport();
                    crossModule.interModuleGraph().moduleDependencies().forEach((module, deps) -> {
                        if (!deps.isEmpty()) {
                            sb.append(module).append(" -> ").append(deps).append("\n");
                        }
                    });
                    
                    // Module metrics
                    sb.append("\n--- Module Metrics ---\n");
                    crossModule.metrics().afferentCoupling().forEach((module, ca) -> {
                        int ce = crossModule.metrics().efferentCoupling().getOrDefault(module, 0);
                        double i = crossModule.metrics().instability().getOrDefault(module, 0.0);
                        sb.append(module).append(": Ca=").append(ca).append(", Ce=").append(ce).append(", I=").append(String.format("%.2f", i)).append("\n");
                    });
                    
                    if (outputFormat.equals("mermaid")) {
                        return report.aggregatedReport().toString() + "\n\n" + sb.toString();
                    } else if (outputFormat.equals("json")) {
                        return toJson(Map.of(
                            "modules", report.moduleReports(),
                            "aggregated", report.aggregatedReport(),
                            "crossModule", crossModule
                        ));
                    }
                    
                    return sb.toString();
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    public static final String MODULE_CAPABILITY_MAP_SCHEMA = """
        {
          "type": "object",
          "properties": {
            "projectRoot": { "type": "string", "description": "Path to project root (parent pom.xml or settings.gradle)" },
            "multi_module": { "type": "boolean", "description": "Analyze all modules in multi-module project (default: true)", "default": true },
            "outputFormat": { "type": "string", "description": "Output format: summary, mermaid, json (default: summary)", "enum": ["summary", "mermaid", "json"], "default": "summary" }
          },
          "required": ["projectRoot"]
        }""";

    @Bean
    public ToolCallback analyzeParallelModules() {
        return McpToolsConfig.tool("analyze_parallel_modules",
                "Run multiple analyzers in parallel across all modules of a multi-module project. Supports: beans, config, vaadin, security, drift, capability_map.",
                PARALLEL_ANALYZE_SCHEMA,
                args -> {
                    Path projectRoot = Paths.get((String) args.get("projectRoot"));
                    String analyzerType = (String) args.get("analyzer"); // beans, config, vaadin, security, drift, capability_map
                    String profile = (String) args.getOrDefault("profile", "");
                    List<String> modulePairs = (List<String>) args.getOrDefault("modulePairs", List.of());
                    
                    Optional<TargetProject> targetProject = TargetProject.discover(projectRoot);
                    if (targetProject.isEmpty()) {
                        return toJson(Map.of("error", "Not a recognized project", "projectRoot", projectRoot.toString()));
                    }
                    
                    ParallelModuleAnalyzer analyzer = new ParallelModuleAnalyzer(projectRoot);
                    TargetProject project = targetProject.get();
                    
                    Map<String, Object> results = new LinkedHashMap<>();
                    
                    try {
                        switch (analyzerType) {
                            case "beans" -> {
                                Map<TargetProject, SpringBeanAnalyzer.SpringBeanAnalysis> beanResults = analyzer.analyzeBeansParallel(project);
                                beanResults.forEach((mod, analysis) -> results.put(mod.name(), analysis));
                            }
                            case "config" -> {
                                Map<TargetProject, SpringConfigValidator.ConfigValidationResult> configResults = analyzer.analyzeConfigParallel(project, profile);
                                configResults.forEach((mod, analysis) -> results.put(mod.name(), analysis));
                            }
                            case "vaadin" -> {
                                Map<TargetProject, VaadinModel> vaadinResults = analyzer.analyzeVaadinParallel(project);
                                vaadinResults.forEach((mod, analysis) -> results.put(mod.name(), analysis));
                            }
                            case "security" -> {
                                Map<TargetProject, SecurityIntentReport> securityResults = analyzer.analyzeSecurityParallel(project);
                                securityResults.forEach((mod, analysis) -> results.put(mod.name(), analysis));
                            }
                            case "capability_map" -> {
                                Map<TargetProject, CapabilityMapReport> capResults = analyzer.analyzeCapabilityMapParallel(project);
                                capResults.forEach((mod, analysis) -> results.put(mod.name(), analysis));
                            }
                            case "drift" -> {
                                List<ParallelModuleAnalyzer.ModulePair> pairs;
                                if (modulePairs.isEmpty()) {
                                    // Default: pair modules with same name
                                    List<TargetProject> modules = project.allProjects();
                                    pairs = modules.stream()
                                        .filter(m -> m.subModule(m.name()).isPresent())
                                        .map(m -> new ParallelModuleAnalyzer.ModulePair(m.name(), m.name()))
                                        .toList();
                                } else {
                                    pairs = modulePairs.stream()
                                        .map(p -> {
                                            String[] parts = p.split(":");
                                            return new ParallelModuleAnalyzer.ModulePair(parts[0], parts.length > 1 ? parts[1] : parts[0]);
                                        })
                                        .toList();
                                }
                                Map<ParallelModuleAnalyzer.ModulePair, DriftReport> driftResults = analyzer.analyzeDriftParallel(project, pairs);
                                driftResults.forEach((mod, analysis) -> results.put(mod.backendModule() + ":" + mod.vaadinModule(), analysis));
                            }
                            default -> results.put("error", "Unknown analyzer: " + analyzerType + ". Supported: beans, config, vaadin, security, drift, capability_map");
                        }
                    } finally {
                        analyzer.shutdown();
                    }
                    
                    return toJson(results);
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    public static final String PARALLEL_ANALYZE_SCHEMA = """
        {
          "type": "object",
          "properties": {
            "projectRoot": { "type": "string", "description": "Path to project root (parent pom.xml or settings.gradle)" },
            "analyzer": { "type": "string", "description": "Analyzer to run: beans, config, vaadin, security, drift, capability_map" },
            "profile": { "type": "string", "description": "Spring profile for config validation", "default": "" },
            "modulePairs": { 
              "type": "array", 
              "description": "Module pairs for drift analysis (format: 'backend:vaadin' or 'module')",
              "items": { "type": "string" }
            }
          },
          "required": ["projectRoot", "analyzer"]
        }""";

    @Bean
    public ToolCallback analyzeBatchModules() {
        return McpToolsConfig.tool("analyze_batch_modules",
                "Run multiple analyzers in a single batch call across all modules of a multi-module project. Returns combined results for all requested analyzers.",
                BATCH_ANALYZE_SCHEMA,
                args -> {
                    Path projectRoot = Paths.get((String) args.get("projectRoot"));
                    List<String> analyzers = (List<String>) args.getOrDefault("analyzers", List.of("beans", "config", "vaadin", "security", "capability_map", "drift"));
                    String profile = (String) args.getOrDefault("profile", "");
                    List<String> modulePairs = (List<String>) args.getOrDefault("modulePairs", List.of());
                    
                    Optional<TargetProject> targetProject = TargetProject.discover(projectRoot);
                    if (targetProject.isEmpty()) {
                        return toJson(Map.of("error", "Not a recognized project", "projectRoot", projectRoot.toString()));
                    }
                    
                    ParallelModuleAnalyzer analyzer = new ParallelModuleAnalyzer(projectRoot);
                    TargetProject project = targetProject.get();
                    
                    Map<String, Object> results = new LinkedHashMap<>();
                    
                    try {
                        for (String analyzerType : analyzers) {
                            switch (analyzerType) {
                                case "beans" -> {
                                    Map<TargetProject, SpringBeanAnalyzer.SpringBeanAnalysis> beanResults = analyzer.analyzeBeansParallel(project);
                                    Map<String, Object> modResults = new LinkedHashMap<>();
                                    beanResults.forEach((mod, analysis) -> modResults.put(mod.name(), analysis));
                                    results.put("beans", modResults);
                                }
                                case "config" -> {
                                    Map<TargetProject, SpringConfigValidator.ConfigValidationResult> configResults = analyzer.analyzeConfigParallel(project, profile);
                                    Map<String, Object> modResults = new LinkedHashMap<>();
                                    configResults.forEach((mod, analysis) -> modResults.put(mod.name(), analysis));
                                    results.put("config", modResults);
                                }
                                case "vaadin" -> {
                                    Map<TargetProject, VaadinModel> vaadinResults = analyzer.analyzeVaadinParallel(project);
                                    Map<String, Object> modResults = new LinkedHashMap<>();
                                    vaadinResults.forEach((mod, analysis) -> modResults.put(mod.name(), analysis));
                                    results.put("vaadin", modResults);
                                }
                                case "security" -> {
                                    Map<TargetProject, SecurityIntentReport> securityResults = analyzer.analyzeSecurityParallel(project);
                                    Map<String, Object> modResults = new LinkedHashMap<>();
                                    securityResults.forEach((mod, analysis) -> modResults.put(mod.name(), analysis));
                                    results.put("security", modResults);
                                }
                                case "capability_map" -> {
                                    Map<TargetProject, CapabilityMapReport> capResults = analyzer.analyzeCapabilityMapParallel(project);
                                    Map<String, Object> modResults = new LinkedHashMap<>();
                                    capResults.forEach((mod, analysis) -> modResults.put(mod.name(), analysis));
                                    results.put("capability_map", modResults);
                                }
                                case "drift" -> {
                                    List<ParallelModuleAnalyzer.ModulePair> pairs;
                                    if (modulePairs.isEmpty()) {
                                        List<TargetProject> modules = project.allProjects();
                                        pairs = modules.stream()
                                            .filter(m -> m.subModule(m.name()).isPresent())
                                            .map(m -> new ParallelModuleAnalyzer.ModulePair(m.name(), m.name()))
                                            .toList();
                                    } else {
                                        pairs = modulePairs.stream()
                                            .map(p -> {
                                                String[] parts = p.split(":");
                                                return new ParallelModuleAnalyzer.ModulePair(parts[0], parts.length > 1 ? parts[1] : parts[0]);
                                            })
                                            .toList();
                                    }
                                    Map<ParallelModuleAnalyzer.ModulePair, DriftReport> driftResults = analyzer.analyzeDriftParallel(project, pairs);
                                    Map<String, Object> modResults = new LinkedHashMap<>();
                                    driftResults.forEach((mod, analysis) -> modResults.put(mod.backendModule() + ":" + mod.vaadinModule(), analysis));
                                    results.put("drift", modResults);
                                }
                                default -> results.put(analyzerType, "Unknown analyzer: " + analyzerType);
                            }
                        }
                    } finally {
                        analyzer.shutdown();
                    }
                    
                    return toJson(results);
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    public static final String BATCH_ANALYZE_SCHEMA = """
        {
          "type": "object",
          "properties": {
            "projectRoot": { "type": "string", "description": "Path to project root (parent pom.xml or settings.gradle)" },
            "analyzers": { 
              "type": "array", 
              "description": "Analyzers to run (default: all)",
              "items": { "type": "string", "enum": ["beans", "config", "vaadin", "security", "capability_map", "drift"] },
              "default": ["beans", "config", "vaadin", "security", "capability_map", "drift"]
            },
            "profile": { "type": "string", "description": "Spring profile for config validation", "default": "" },
            "modulePairs": { 
              "type": "array", 
              "description": "Module pairs for drift analysis (format: 'backend:vaadin' or 'module')",
              "items": { "type": "string" }
            }
          },
          "required": ["projectRoot"]
        }""";

    public static final String BUILD_TEST_SCHEMA = """
        {
          "type": "object",
          "properties": {
            "projectRoot": { "type": "string", "description": "Path to project root" },
            "phase": { "type": "string", "description": "Phase: clean, compile, test, coverage, all (default: compile)", "enum": ["clean", "compile", "test", "coverage", "all"], "default": "compile" },
            "cleanFirst": { "type": "boolean", "description": "Clean before compile (default: false)", "default": false },
            "multi_module": { "type": "boolean", "description": "Build/test all modules in multi-module project (default: true)", "default": true }
          },
          "required": ["projectRoot"]
        }""";

    public static final String CROSS_MODULE_DEP_SCHEMA = """
        {
          "type": "object",
          "properties": {
            "projectRoot": { "type": "string", "description": "Path to project root (parent pom.xml or settings.gradle)" },
            "multi_module": { "type": "boolean", "description": "Analyze all modules in multi-module project (default: true)", "default": true }
          },
          "required": ["projectRoot"]
        }""";
}