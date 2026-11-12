package com.backendmcp.mcp;

import com.backendmcp.archunit.ArchUnitAnalyzer;
import com.backendmcp.analysis.OpenApiAnalyzer;
import com.backendmcp.analysis.OpenApiDriftAnalyzer;
import com.backendmcp.analysis.OpenApiValidator;
import com.backendmcp.backend.BackendAnalyzer;
import com.backendmcp.backend.BackendModel;
import com.backendmcp.capability.CapabilityMapAnalyzer;
import com.backendmcp.capability.CapabilityMapReport;
import com.backendmcp.config.ConfigLoader;
import com.backendmcp.config.DriftInspectorConfig;
import com.backendmcp.dataflow.DataFlowAnalyzer;
import com.backendmcp.dataflow.DataFlowReport;
import com.backendmcp.drift.DriftDetector;
import com.backendmcp.incremental.IncrementalAnalyzer;
import com.backendmcp.model.DriftReport;
import com.backendmcp.model.OpenApiDrift;
import com.backendmcp.model.OpenApiDriftReport;
import com.backendmcp.model.OpenApiSpec;
import com.backendmcp.platform.BuildResult;
import com.backendmcp.platform.BuildSystem;
import com.backendmcp.platform.PlatformAnalyzer;
import com.backendmcp.platform.PlatformAnalysisResult;
import com.backendmcp.platform.ProjectBuilder;
import com.backendmcp.platform.TargetProject;
import com.backendmcp.report.JsonReportGenerator;
import com.backendmcp.security.SecurityIntentAnalyzer;
import com.backendmcp.security.SecurityIntentReport;
import com.backendmcp.security.SecurityFinding;
import com.backendmcp.security.SecretsScanner;
import com.backendmcp.tracing.TracingRunner;
import com.backendmcp.ui.VaadinUITester;
import com.backendmcp.ui.VaadinUITestResult;
import com.backendmcp.verification.CrossTierVerifier;
import com.backendmcp.verification.CrossTierVerificationReport;
import com.backendmcp.verification.DeadCodeDetector;
import com.backendmcp.verification.DeadCodeReport;
import com.backendmcp.vaadin.NavigationAnalyzer;
import com.backendmcp.vaadin.NavigationReport;
import com.backendmcp.vaadin.UserFlowAnalyzer;
import com.backendmcp.vaadin.UserFlowReport;
import com.backendmcp.vaadin.VaadinAnalyzer;
import com.backendmcp.vaadin.VaadinModel;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.DefaultToolDefinition;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Spring AI MCP tool configuration.
 * <p>
 * Exposes every backend-mcp analyzer as a Spring AI {@link ToolCallback} bean.
 * These {@link ToolCallback}s are consumed by {@link StdioMcpServer} (a manual
 * stdio JSON-RPC MCP server) because MCP SDK 0.18.2's async stdio transport does
 * not return responses for {@code tools/list} and {@code tools/call}. The
 * {@link StdioMcpServer} converts these {@link ToolCallback}s into MCP tool
 * definitions and serves them over stdio transport.
 * <p>
 * Every analyzer tool accepts an optional {@code configFile} parameter (default
 * {@code drift-inspector.yaml}) that controls exclusions, severities, output
 * format, and annotation settings as defined in {@link DriftInspectorConfig}.
 */
@Configuration
public class McpToolsConfig {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    /* ------------------------------------------------------------------ */
    /* Helper: build a ToolCallback from name, description, schema, logic */
    /* ------------------------------------------------------------------ */

    private static ToolCallback tool(String name, String description, String inputSchema,
                                     Function<Map<String, Object>, String> logic) {
        ToolDefinition def = DefaultToolDefinition.builder()
                .name(name)
                .description(description)
                .inputSchema(inputSchema)
                .build();
        return new ToolCallback() {
            @Override public ToolDefinition getToolDefinition() { return def; }
            @Override public String call(String input) {
                try {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> args = MAPPER.readValue(input, Map.class);
                    return logic.apply(args);
                } catch (Exception e) {
                    return "{\"error\": \"" + e.getMessage() + "\"}";
                }
            }
        };
    }

    /* --------------------------------------------------------------- */
    /* Schema fragments                                                */
    /* --------------------------------------------------------------- */

    private static final String BACKEND_VAADIN_SCHEMA = """
        {
          "type": "object",
          "properties": {
            "backendRoot": { "type": "string", "description": "Path to backend source root" },
            "vaadinRoot": { "type": "string", "description": "Path to Vaadin source root" },
            "configFile": { "type": "string", "description": "Optional config file path (default drift-inspector.yaml)" }
          },
          "required": ["backendRoot", "vaadinRoot"]
        }""";

    private static final String BACKEND_ONLY_SCHEMA = """
        {
          "type": "object",
          "properties": {
            "backendRoot": { "type": "string", "description": "Path to backend source root" },
            "configFile": { "type": "string", "description": "Optional config file path (default drift-inspector.yaml)" }
          },
          "required": ["backendRoot"]
        }""";

    private static final String VAADIN_ONLY_SCHEMA = """
        {
          "type": "object",
          "properties": {
            "vaadinRoot": { "type": "string", "description": "Path to Vaadin source root" },
            "configFile": { "type": "string", "description": "Optional config file path (default drift-inspector.yaml)" }
          },
          "required": ["vaadinRoot"]
        }""";

    private static final String PROJECT_SCHEMA = """
        {
          "type": "object",
          "properties": {
            "projectRoot": { "type": "string", "description": "Path to project root" }
          },
          "required": ["projectRoot"]
        }""";

    /* --------------------------------------------------------------- */
    /* Drift                                                           */
    /* --------------------------------------------------------------- */

    @Bean
    public ToolCallback analyzeDrift() {
        return tool("analyze_drift",
                "Analyze drift between Spring Boot backend and Vaadin frontend. Detects orphaned bindings, missing UI features, and structural issues.",
                BACKEND_VAADIN_SCHEMA,
                args -> {
                    Path backend = Paths.get((String) args.get("backendRoot"));
                    Path vaadin = Paths.get((String) args.get("vaadinRoot"));
                    String configFile = (String) args.getOrDefault("configFile", "drift-inspector.yaml");
                    DriftInspectorConfig config = ConfigLoader.load(Paths.get(configFile));
                    DriftReport report = new DriftDetector(config).detect(backend, vaadin);
                    return summary(report);
                });
    }

    @Bean
    public ToolCallback analyzeDriftIncremental() {
        return tool("analyze_drift_incremental",
                "Analyze drift with incremental caching for faster repeated runs on large codebases.",
                """
                {
                  "type": "object",
                  "properties": {
                    "backendRoot": { "type": "string", "description": "Path to backend source root" },
                    "vaadinRoot": { "type": "string", "description": "Path to Vaadin source root" },
                    "configFile": { "type": "string", "description": "Optional config file path (default drift-inspector.yaml)" },
                    "cacheDir": { "type": "string", "description": "Cache directory (default .drift-cache)" }
                  },
                  "required": ["backendRoot", "vaadinRoot"]
                }""",
                args -> {
                    Path backend = Paths.get((String) args.get("backendRoot"));
                    Path vaadin = Paths.get((String) args.get("vaadinRoot"));
                    String configFile = (String) args.getOrDefault("configFile", "drift-inspector.yaml");
                    String cacheDir = (String) args.getOrDefault("cacheDir", ".drift-cache");
                    DriftInspectorConfig config = ConfigLoader.load(Paths.get(configFile));
                    try (IncrementalAnalyzer analyzer = new IncrementalAnalyzer(Paths.get(cacheDir), config)) {
                        DriftReport report = analyzer.analyzeIncremental(backend, vaadin);
                        return summary(report);
                    }
                });
    }

    /* --------------------------------------------------------------- */
    /* Capability map                                                  */
    /* --------------------------------------------------------------- */

    @Bean
    public ToolCallback generateCapabilityMap() {
        return tool("generate_capability_map",
                "Generate a C4 architecture diagram (Mermaid) showing backend capabilities and Vaadin views.",
                BACKEND_VAADIN_SCHEMA,
                args -> {
                    Path backend = Paths.get((String) args.get("backendRoot"));
                    Path vaadin = Paths.get((String) args.get("vaadinRoot"));
                    CapabilityMapAnalyzer analyzer = new CapabilityMapAnalyzer(backend, vaadin);
                    CapabilityMapReport report = analyzer.analyze(backend, vaadin);
                    return analyzer.toC4Mermaid(report);
                });
    }

    /* --------------------------------------------------------------- */
    /* Security                                                        */
    /* --------------------------------------------------------------- */

    @Bean
    public ToolCallback securityScan() {
        return tool("security_scan",
                "Run security intent analysis on Spring Boot backend to find vulnerabilities and security issues.",
                BACKEND_ONLY_SCHEMA,
                args -> {
                    Path backend = Paths.get((String) args.get("backendRoot"));
                    String configFile = (String) args.getOrDefault("configFile", "drift-inspector.yaml");
                    DriftInspectorConfig config = ConfigLoader.load(Paths.get(configFile));
                    SecurityIntentAnalyzer analyzer = new SecurityIntentAnalyzer(backend);
                    SecurityIntentReport report = analyzer.analyze(backend);
                    StringBuilder sb = new StringBuilder();
                    sb.append("=== Security Scan Report ===\n");
                    sb.append("Total findings: ").append(report.getTotalFindings()).append("\n");
                    sb.append("Critical: ").append(report.getCriticalCount()).append("\n");
                    sb.append("High: ").append(report.getHighCount()).append("\n");
                    sb.append("Medium: ").append(report.getMediumCount()).append("\n");
                    sb.append("Low: ").append(report.getLowCount()).append("\n\n");
                    for (SecurityFinding f : report.getFindings()) {
                        sb.append("[").append(f.getSeverity()).append("] ")
                                .append(f.getClassName()).append(".").append(f.getMethodName())
                                .append(" - ").append(f.getDescription()).append("\n");
                    }
                    return sb.toString();
                });
    }

    /* --------------------------------------------------------------- */
    /* Navigation                                                      */
    /* --------------------------------------------------------------- */

    @Bean
    public ToolCallback analyzeNavigation() {
        return tool("analyze_navigation",
                "Analyze Vaadin navigation, layout, theming, and interactive elements across all views.",
                VAADIN_ONLY_SCHEMA,
                args -> {
                    Path vaadin = Paths.get((String) args.get("vaadinRoot"));
                    String configFile = (String) args.getOrDefault("configFile", "drift-inspector.yaml");
                    DriftInspectorConfig config = ConfigLoader.load(Paths.get(configFile));
                    NavigationAnalyzer analyzer = new NavigationAnalyzer();
                    NavigationReport report = analyzer.analyze(vaadin);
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
                });
    }

    /* --------------------------------------------------------------- */
    /* Data flow                                                       */
    /* --------------------------------------------------------------- */

    @Bean
    public ToolCallback analyzeDataflow() {
        return tool("analyze_dataflow",
                "Analyze data flow from controllers through services to repositories. Detects N+1 queries, missing @Transactional, taint tracking, SpEL issues, and lazy loading risks.",
                BACKEND_VAADIN_SCHEMA,
                args -> {
                    Path backend = Paths.get((String) args.get("backendRoot"));
                    Path vaadin = Paths.get((String) args.get("vaadinRoot"));
                    String configFile = (String) args.getOrDefault("configFile", "drift-inspector.yaml");
                    DriftInspectorConfig config = ConfigLoader.load(Paths.get(configFile));
                    DataFlowAnalyzer analyzer = new DataFlowAnalyzer(backend, vaadin);
                    DataFlowReport report = analyzer.analyze(backend, vaadin);
                    return dataflowSummary(report);
                });
    }

    /* --------------------------------------------------------------- */
    /* OpenAPI                                                         */
    /* --------------------------------------------------------------- */

    @Bean
    public ToolCallback analyzeOpenApi() {
        return tool("analyze_openapi",
                "Parse and analyze OpenAPI/Swagger specification files (YAML or JSON) to extract endpoints, schemas, security schemes, and parameters.",
                """
                {
                  "type": "object",
                  "properties": {
                    "backendRoot": { "type": "string", "description": "Path to backend source root" },
                    "specFile": { "type": "string", "description": "Optional specific OpenAPI spec file path" },
                    "configFile": { "type": "string", "description": "Optional config file path (default drift-inspector.yaml)" }
                  },
                  "required": ["backendRoot"]
                }""",
                args -> {
                    Path backend = Paths.get((String) args.get("backendRoot"));
                    String configFile = (String) args.getOrDefault("configFile", "drift-inspector.yaml");
                    DriftInspectorConfig config = ConfigLoader.load(Paths.get(configFile));
                    String specFile = (String) args.getOrDefault("specFile", "");
                    OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
                    OpenApiSpec spec;
                    if (!specFile.isEmpty()) {
                        spec = analyzer.analyze(Paths.get(specFile));
                    } else {
                        spec = analyzer.analyze(backend, backend);
                    }
                    return openApiSummary(spec);
                });
    }

    @Bean
    public ToolCallback analyzeOpenApiDrift() {
        return tool("analyze_openapi_drift",
                "Compare Spring Boot controllers against OpenAPI spec and Vaadin views. Detects drift including missing endpoints, method mismatches, security gaps, parameter/response inconsistencies.",
                BACKEND_VAADIN_SCHEMA,
                args -> {
                    Path backend = Paths.get((String) args.get("backendRoot"));
                    Path vaadin = Paths.get((String) args.get("vaadinRoot"));
                    BackendAnalyzer ba = new BackendAnalyzer(backend);
                    BackendModel backendModel = ba.analyze(backend);
                    OpenApiSpec openApiSpec = new OpenApiAnalyzer().analyze(backend, backend);
                    VaadinModel vaadinModel = new VaadinAnalyzer().analyze(vaadin);
                    List<OpenApiDrift> drifts = new OpenApiDriftAnalyzer().analyze(backendModel, openApiSpec, vaadinModel);
                    OpenApiDriftReport report = OpenApiDriftReport.fromDrifts(drifts);
                    return openApiDriftSummary(report);
                });
    }

    @Bean
    public ToolCallback analyzeBackend() {
        return tool("analyze_backend",
                "Deep analysis of Spring Boot backend: controllers, services, repositories, entities, DTOs, enums.",
                BACKEND_ONLY_SCHEMA,
                args -> {
                    Path backend = Paths.get((String) args.get("backendRoot"));
                    String configFile = (String) args.getOrDefault("configFile", "drift-inspector.yaml");
                    DriftInspectorConfig config = ConfigLoader.load(Paths.get(configFile));
                    BackendModel model = new BackendAnalyzer(backend).analyze(backend);
                    return backendSummary(model);
                });
    }

    @Bean
    public ToolCallback analyzeVaadinFull() {
        return tool("analyze_vaadin_full",
                "Comprehensive Vaadin Flow analysis: views, components, binders, grids, navigation, and security annotations.",
                VAADIN_ONLY_SCHEMA,
                args -> {
                    Path vaadin = Paths.get((String) args.get("vaadinRoot"));
                    String configFile = (String) args.getOrDefault("configFile", "drift-inspector.yaml");
                    DriftInspectorConfig config = ConfigLoader.load(Paths.get(configFile));
                    VaadinModel model = new VaadinAnalyzer().analyze(vaadin);
                    return vaadinSummary(model);
                });
    }

    @Bean
    public ToolCallback analyzeUserFlow() {
        return tool("analyze_user_flow",
                "Analyze user navigation flows in Vaadin applications. Builds a graph of views and navigation edges. Returns Mermaid flowchart.",
                VAADIN_ONLY_SCHEMA,
                args -> {
                    Path vaadin = Paths.get((String) args.get("vaadinRoot"));
                    String configFile = (String) args.getOrDefault("configFile", "drift-inspector.yaml");
                    DriftInspectorConfig config = ConfigLoader.load(Paths.get(configFile));
                    UserFlowReport report = new UserFlowAnalyzer().analyze(vaadin);
                    return userFlowSummary(report);
                });
    }

    @Bean
    public ToolCallback generateJsonReport() {
        return tool("generate_json_report",
                "Generate a JSON drift report and write it to the specified output file.",
                """
                {
                  "type": "object",
                  "properties": {
                    "backendRoot": { "type": "string", "description": "Path to backend source root" },
                    "vaadinRoot": { "type": "string", "description": "Path to Vaadin source root" },
                    "configFile": { "type": "string", "description": "Optional config file path (default drift-inspector.yaml)" },
                    "outputFile": { "type": "string", "description": "Output JSON file path" }
                  },
                  "required": ["backendRoot", "vaadinRoot", "outputFile"]
                }""",
                args -> {
                    Path backend = Paths.get((String) args.get("backendRoot"));
                    Path vaadin = Paths.get((String) args.get("vaadinRoot"));
                    String configFile = (String) args.getOrDefault("configFile", "drift-inspector.yaml");
                    String outputFile = (String) args.get("outputFile");
                    DriftInspectorConfig config = ConfigLoader.load(Paths.get(configFile));
                    DriftReport report = new DriftDetector(config).detect(backend, vaadin);
                    try {
                        new JsonReportGenerator().generate(report, Paths.get(outputFile));
                    } catch (java.io.IOException e) {
                        return "Failed to write JSON report: " + e.getMessage();
                    }
                    return "=== JSON Report Generated ===\nOutput file: " + outputFile
                            + "\nOrphaned Bindings: " + report.orphanedVaadinBindings().size()
                            + "\nMissing UI Features: " + report.missingUiForBackendFeatures().size()
                            + "\nStructural Issues: " + report.structuralIssues().size();
                });
    }

    /* --------------------------------------------------------------- */
    /* Platform / build / test / coverage / tracing                    */
    /* --------------------------------------------------------------- */

    @Bean
    public ToolCallback analyzePlatform() {
        return tool("analyze_platform",
                "Full platform analysis: builds backend/Vaadin projects, runs tests, executes all analyzers, and collects coverage data.",
                """
                {
                  "type": "object",
                  "properties": {
                    "backendRoot": { "type": "string", "description": "Path to backend source root" },
                    "vaadinRoot": { "type": "string", "description": "Path to Vaadin source root" },
                    "openApiSpec": { "type": "string", "description": "Optional OpenAPI spec file path" },
                    "configFile": { "type": "string", "description": "Optional config file path (default drift-inspector.yaml)" },
                    "timeoutMinutes": { "type": "integer", "description": "Build/test timeout in minutes (default 10)" }
                  },
                  "required": ["backendRoot"]
                }""",
                args -> {
                    Path backend = Paths.get((String) args.get("backendRoot"));
                    String configFile = (String) args.getOrDefault("configFile", "drift-inspector.yaml");
                    DriftInspectorConfig config = ConfigLoader.load(Paths.get(configFile));
                    String vaadin = (String) args.getOrDefault("vaadinRoot", "");
                    String openApiSpec = (String) args.getOrDefault("openApiSpec", "");
                    Integer timeout = (Integer) args.getOrDefault("timeoutMinutes", 10);
                    PlatformAnalyzer.Builder builder = PlatformAnalyzer.forBackend(backend);
                    if (!vaadin.isEmpty()) builder.vaadinRoot(Paths.get(vaadin));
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
                    return sb.toString();
                });
    }

    @Bean
    public ToolCallback buildProject() {
        return tool("build_project",
                "Build a target project (Maven or Gradle). Compiles source code and returns build result.",
                PROJECT_SCHEMA,
                args -> {
                    Path root = Paths.get((String) args.get("projectRoot"));
                    boolean clean = (Boolean) args.getOrDefault("cleanFirst", false);
                    TargetProject project = TargetProject.discover(root)
                            .orElseThrow(() -> new IllegalStateException("No recognized build system at: " + root));
                    ProjectBuilder builder = project.builder();
                    BuildResult result = clean ? builder.cleanCompile() : builder.compile();
                    return buildSummary(project, result);
                });
    }

    @Bean
    public ToolCallback testProject() {
        return tool("test_project",
                "Run tests on a target project (Maven or Gradle). Returns test result.",
                PROJECT_SCHEMA,
                args -> {
                    Path root = Paths.get((String) args.get("projectRoot"));
                    TargetProject project = TargetProject.discover(root)
                            .orElseThrow(() -> new IllegalStateException("No recognized build system at: " + root));
                    BuildResult result = project.builder().test();
                    return buildSummary(project, result);
                });
    }

    @Bean
    public ToolCallback collectCoverage() {
        return tool("collect_coverage",
                "Collect JaCoCo coverage data from a target project.",
                PROJECT_SCHEMA,
                args -> {
                    Path root = Paths.get((String) args.get("projectRoot"));
                    StringBuilder sb = new StringBuilder();
                    sb.append("=== Coverage Collection ===\nProject: ").append(root).append("\n\n");
                    java.nio.file.Path exec = root.resolve("target/jacoco.exec");
                    sb.append("JaCoCo exec: ").append(java.nio.file.Files.exists(exec) ? exec + " (exists)" : "not found").append("\n");
                    java.nio.file.Path xml = root.resolve("target/site/jacoco/jacoco.xml");
                    sb.append("JaCoCo XML: ").append(java.nio.file.Files.exists(xml) ? xml + " (exists)" : "not found").append("\n");
                    java.nio.file.Path html = root.resolve("target/site/jacoco/index.html");
                    sb.append("JaCoCo HTML: ").append(java.nio.file.Files.exists(html) ? html + " (exists)" : "not found").append("\n");
                    return sb.toString();
                });
    }

    @Bean
    public ToolCallback traceRuntime() {
        return tool("trace_runtime",
                "Run a target application with the tracing agent attached. Captures method call traces with timing and exception data.",
                """
                {
                  "type": "object",
                  "properties": {
                    "projectRoot": { "type": "string", "description": "Path to target project root" },
                    "agentJar": { "type": "string", "description": "Path to tracing agent JAR" },
                    "mainClass": { "type": "string", "description": "Main class to run" },
                    "outputFile": { "type": "string", "description": "Output file for trace data" },
                    "jvmArgs": { "type": "array", "items": { "type": "string" }, "description": "Additional JVM arguments" },
                    "timeoutMinutes": { "type": "integer", "description": "Execution timeout in minutes (default 10)" }
                  },
                  "required": ["projectRoot", "agentJar", "mainClass"]
                }""",
                args -> {
                    Path projectRoot = Paths.get((String) args.get("projectRoot"));
                    Path agentJar = Paths.get((String) args.get("agentJar"));
                    String mainClass = (String) args.get("mainClass");
                    String outputFile = (String) args.getOrDefault("outputFile", "");
                    @SuppressWarnings("unchecked")
                    List<String> jvmArgs = (List<String>) args.getOrDefault("jvmArgs", List.of());
                    Integer timeout = (Integer) args.getOrDefault("timeoutMinutes", 10);
                    TracingRunner runner = new TracingRunner.Builder()
                            .targetProjectRoot(projectRoot)
                            .agentJar(agentJar)
                            .outputFile(outputFile.isEmpty() ? null : Paths.get(outputFile))
                            .jvmArgs(jvmArgs)
                            .timeout(java.time.Duration.ofMinutes(timeout))
                            .build();
                    BuildResult result = runner.runWithTracing(mainClass);
                    return buildSummary(null, result) + "\nTrace output: "
                            + (outputFile.isEmpty() ? projectRoot.resolve("tracing-output.jsonl") : Paths.get(outputFile));
                });
    }

    @Bean
    public ToolCallback traceRuntimeJar() {
        return tool("trace_runtime_jar",
                "Run a fat JAR with the tracing agent attached. Captures method call traces with timing and exception data.",
                """
                {
                  "type": "object",
                  "properties": {
                    "fatJar": { "type": "string", "description": "Path to fat JAR" },
                    "agentJar": { "type": "string", "description": "Path to tracing agent JAR" },
                    "outputFile": { "type": "string", "description": "Output file for trace data" },
                    "jvmArgs": { "type": "array", "items": { "type": "string" }, "description": "Additional JVM arguments" },
                    "timeoutMinutes": { "type": "integer", "description": "Execution timeout in minutes (default 10)" }
                  },
                  "required": ["fatJar", "agentJar"]
                }""",
                args -> {
                    Path fatJar = Paths.get((String) args.get("fatJar"));
                    Path agentJar = Paths.get((String) args.get("agentJar"));
                    String outputFile = (String) args.getOrDefault("outputFile", "");
                    @SuppressWarnings("unchecked")
                    List<String> jvmArgs = (List<String>) args.getOrDefault("jvmArgs", List.of());
                    Integer timeout = (Integer) args.getOrDefault("timeoutMinutes", 10);
                    TracingRunner runner = new TracingRunner.Builder()
                            .targetProjectRoot(fatJar.getParent())
                            .agentJar(agentJar)
                            .outputFile(outputFile.isEmpty() ? null : Paths.get(outputFile))
                            .jvmArgs(jvmArgs)
                            .timeout(java.time.Duration.ofMinutes(timeout))
                            .build();
                    BuildResult result = runner.runWithTracingAndJar(fatJar);
                    return buildSummary(null, result) + "\nTrace output: "
                            + (outputFile.isEmpty() ? fatJar.getParent().resolve("tracing-output.jsonl") : Paths.get(outputFile));
                });
    }

    @Bean
    public ToolCallback testVaadinUI() {
        return tool("test_vaadin_ui",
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
                });
    }

    /* --------------------------------------------------------------- */
    /* Cross-tier verification                                         */
    /* --------------------------------------------------------------- */

    @Bean
    public ToolCallback verifyCrossTier() {
        return tool("verify_cross_tier",
                "Cross-tier verification between Spring Boot backend endpoints and Vaadin frontend views.",
                BACKEND_VAADIN_SCHEMA,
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
                });
    }

    /* --------------------------------------------------------------- */
    /* Dead code                                                       */
    /* --------------------------------------------------------------- */

    @Bean
    public ToolCallback detectDeadCode() {
        return tool("detect_dead_code",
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
                    TargetProject project = TargetProject.discover(root)
                            .orElseThrow(() -> new IllegalStateException("No recognized build system at: " + root));
                    DeadCodeDetector detector;
                    if (!jacocoPath.isEmpty()) {
                        detector = new DeadCodeDetector.Builder().project(project).jacocoReportPath(Paths.get(jacocoPath)).build();
                    } else {
                        detector = new DeadCodeDetector.Builder().project(project).build();
                    }
                    DeadCodeReport report = detector.analyze();
                    return report.toSummary();
                });
    }

    /* --------------------------------------------------------------- */
    /* ArchUnit                                                        */
    /* --------------------------------------------------------------- */

    @Bean
    public ToolCallback analyzeArchUnit() {
        return tool("analyze_archunit",
                "Run all ArchUnit architecture rules against a target project.",
                PROJECT_SCHEMA,
                args -> archUnit(args, null));
    }

    @Bean
    public ToolCallback analyzeArchUnitTransaction() {
        return tool("analyze_archunit_transaction",
                "Check transaction enforcement rules.",
                PROJECT_SCHEMA,
                args -> archUnit(args, "transaction"));
    }

    @Bean
    public ToolCallback analyzeArchUnitSecurity() {
        return tool("analyze_archunit_security",
                "Check security authorization rules.",
                PROJECT_SCHEMA,
                args -> archUnit(args, "security"));
    }

    @Bean
    public ToolCallback analyzeArchUnitRepository() {
        return tool("analyze_archunit_repository",
                "Check repository query optimization rules.",
                PROJECT_SCHEMA,
                args -> archUnit(args, "repository"));
    }

    @Bean
    public ToolCallback analyzeArchUnitArchitecture() {
        return tool("analyze_archunit_architecture",
                "Check architecture governance rules.",
                PROJECT_SCHEMA,
                args -> archUnit(args, "architecture"));
    }

    private String archUnit(Map<String, Object> args, String category) {
        Path root = Paths.get((String) args.get("projectRoot"));
        ArchUnitAnalyzer analyzer = new ArchUnitAnalyzer();
        com.backendmcp.archunit.ArchUnitAnalyzer.ArchUnitResult result;
        if (category == null) result = analyzer.analyze(root);
        else result = analyzer.analyzeCategory(root, category);
        return analyzer.toSummary(result);
    }

    /* --------------------------------------------------------------- */
    /* Summaries                                                       */
    /* --------------------------------------------------------------- */

    private static String summary(DriftReport report) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== Drift Report ===\n");
        sb.append("Orphaned Vaadin Bindings: ").append(report.orphanedVaadinBindings().size()).append("\n");
        sb.append("Missing UI for Backend Features: ").append(report.missingUiForBackendFeatures().size()).append("\n");
        sb.append("Structural Issues: ").append(report.structuralIssues().size()).append("\n");
        sb.append("Summary: ").append(report.summary()).append("\n");
        return sb.toString();
    }

    private static String dataflowSummary(DataFlowReport report) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== Data Flow Analysis Report ===\n");
        sb.append("Total traces: ").append(report.getTotalTraces()).append("\n");
        sb.append("Total issues: ").append(report.getTotalIssues()).append("\n");
        sb.append("Critical: ").append(report.getCriticalCount()).append("\n");
        sb.append("High: ").append(report.getHighCount()).append("\n");
        sb.append("Medium: ").append(report.getMediumCount()).append("\n");
        sb.append("Low: ").append(report.getLowCount()).append("\n\n");
        report.getIssuesByType().forEach((t, c) -> sb.append("  ").append(t).append(": ").append(c).append("\n"));
        return sb.toString();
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

    private static String backendSummary(BackendModel model) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== Backend Analysis Report ===\n");
        sb.append("Controller Endpoints: ").append(model.endpoints().size()).append("\n");
        sb.append("Service Methods: ").append(model.serviceMethods().size()).append("\n");
        sb.append("Repository Methods: ").append(model.repositoryMethods().size()).append("\n");
        sb.append("Entity Fields: ").append(model.entityFields().size()).append("\n");
        sb.append("DTOs: ").append(model.dtos().size()).append("\n");
        sb.append("Enums: ").append(model.enums().size()).append("\n");
        return sb.toString();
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
}
