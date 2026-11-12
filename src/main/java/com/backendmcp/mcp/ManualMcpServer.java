package com.backendmcp.mcp;

import com.backendmcp.archunit.ArchUnitAnalyzer;
import com.backendmcp.archunit.ArchUnitAnalyzer.ArchUnitResult;
import com.backendmcp.analysis.OpenApiAnalyzer;
import com.backendmcp.analysis.OpenApiDriftAnalyzer;
import com.backendmcp.backend.BackendAnalyzer;
import com.backendmcp.backend.BackendModel;
import com.backendmcp.backend.ControllerEndpoint;
import com.backendmcp.backend.ServiceMethod;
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
import com.backendmcp.tracing.TracingAgent;
import com.backendmcp.tracing.TracingRunner;
import com.backendmcp.ui.VaadinUITester;
import com.backendmcp.ui.VaadinUITestResult;
import com.backendmcp.verification.CrossTierVerifier;
import com.backendmcp.verification.CrossTierVerificationReport;
import com.backendmcp.verification.DeadCodeDetector;
import com.backendmcp.verification.DeadCodeReport;
import com.backendmcp.security.SecurityIntentAnalyzer;
import com.backendmcp.security.SecurityIntentReport;
import com.backendmcp.security.SecurityFinding;
import com.backendmcp.vaadin.NavigationAnalyzer;
import com.backendmcp.vaadin.NavigationReport;
import com.backendmcp.vaadin.UserFlowAnalyzer;
import com.backendmcp.vaadin.UserFlowReport;
import com.backendmcp.vaadin.VaadinAnalyzer;
import com.backendmcp.vaadin.VaadinModel;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.node.ArrayNode;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;

record ToolResult(List<TextContent> content, boolean isError) {}

record TextContent(String text) {}

public class ManualMcpServer {

    private final ObjectMapper mapper = new ObjectMapper();
    private final BufferedReader reader = new BufferedReader(new InputStreamReader(System.in));
    private final PrintWriter writer = new PrintWriter(System.out, true);
    private final Map<String, ToolHandler> tools = new ConcurrentHashMap<>();
    private boolean initialized = false;

    public ManualMcpServer() {
        registerTools();
    }

    private void registerTools() {
        tools.put("analyze_drift", new ToolHandler(
                "analyze_drift",
                "Analyze drift between Spring Boot backend and Vaadin frontend. Detects orphaned bindings, missing UI features, and structural issues.",
                Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "backendRoot", Map.of("type", "string", "description", "Path to backend source root"),
                                "vaadinRoot", Map.of("type", "string", "description", "Path to Vaadin source root"),
                                "configFile", Map.of("type", "string", "description", "Optional config file path", "default", "drift-inspector.yaml")
                        ),
                        "required", List.of("backendRoot", "vaadinRoot")
                ),
                this::handleAnalyzeDrift
        ));

        tools.put("analyze_drift_incremental", new ToolHandler(
                "analyze_drift_incremental",
                "Analyze drift with incremental caching for faster repeated runs on large codebases.",
                Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "backendRoot", Map.of("type", "string", "description", "Path to backend source root"),
                                "vaadinRoot", Map.of("type", "string", "description", "Path to Vaadin source root"),
                                "configFile", Map.of("type", "string", "description", "Optional config file path", "default", "drift-inspector.yaml"),
                                "cacheDir", Map.of("type", "string", "description", "Cache directory", "default", ".drift-cache")
                        ),
                        "required", List.of("backendRoot", "vaadinRoot")
                ),
                this::handleAnalyzeDriftIncremental
        ));

        tools.put("generate_capability_map", new ToolHandler(
                "generate_capability_map",
                "Generate a C4 architecture diagram (Mermaid) showing backend capabilities and Vaadin views.",
                Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "backendRoot", Map.of("type", "string", "description", "Path to backend source root"),
                                "vaadinRoot", Map.of("type", "string", "description", "Path to Vaadin source root")
                        ),
                        "required", List.of("backendRoot", "vaadinRoot")
                ),
                this::handleGenerateCapabilityMap
        ));

        tools.put("security_scan", new ToolHandler(
                "security_scan",
                "Run security intent analysis on Spring Boot backend to find vulnerabilities and security issues.",
                Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "backendRoot", Map.of("type", "string", "description", "Path to backend source root")
                        ),
                        "required", List.of("backendRoot")
                ),
                this::handleSecurityScan
        ));

        tools.put("analyze_navigation", new ToolHandler(
                "analyze_navigation",
                "Analyze Vaadin navigation, layout, theming, and interactive elements across all views.",
                Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "vaadinRoot", Map.of("type", "string", "description", "Path to Vaadin source root")
                        ),
                        "required", List.of("vaadinRoot")
                ),
                this::handleAnalyzeNavigation
        ));

        tools.put("analyze_dataflow", new ToolHandler(
                "analyze_dataflow",
                "Analyze data flow from controllers through services to repositories. Detects N+1 queries, missing @Transactional, taint tracking, SpEL issues, and lazy loading risks.",
                Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "backendRoot", Map.of("type", "string", "description", "Path to backend source root"),
                                "vaadinRoot", Map.of("type", "string", "description", "Path to Vaadin source root")
                        ),
                        "required", List.of("backendRoot", "vaadinRoot")
                ),
                this::handleAnalyzeDataflow
        ));

        tools.put("analyze_openapi", new ToolHandler(
                "analyze_openapi",
                "Parse and analyze OpenAPI/Swagger specification files (YAML or JSON) to extract endpoints, schemas, security schemes, and parameters.",
                Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "backendRoot", Map.of("type", "string", "description", "Path to backend source root"),
                                "specFile", Map.of("type", "string", "description", "Optional specific OpenAPI spec file path")
                        ),
                        "required", List.of("backendRoot")
                ),
                this::handleAnalyzeOpenApi
        ));

        tools.put("analyze_openapi_drift", new ToolHandler(
                "analyze_openapi_drift",
                "Compare Spring Boot controllers against OpenAPI spec and Vaadin views. Detects 18 drift types including missing endpoints, method mismatches, path variable issues, security gaps, parameter/response inconsistencies.",
                Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "backendRoot", Map.of("type", "string", "description", "Path to backend source root"),
                                "vaadinRoot", Map.of("type", "string", "description", "Path to Vaadin source root")
                        ),
                        "required", List.of("backendRoot", "vaadinRoot")
                ),
                this::handleAnalyzeOpenApiDrift
        ));

        tools.put("analyze_backend", new ToolHandler(
                "analyze_backend",
                "Deep analysis of Spring Boot backend: controllers, services, repositories, entities, DTOs, enums. Extracts endpoints with full metadata including security annotations (PreAuthorize, Secured, RolesAllowed), SpEL expressions, and generic type resolution.",
                Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "backendRoot", Map.of("type", "string", "description", "Path to backend source root")
                        ),
                        "required", List.of("backendRoot")
                ),
                this::handleAnalyzeBackend
        ));

        tools.put("analyze_vaadin_full", new ToolHandler(
                "analyze_vaadin_full",
                "Comprehensive Vaadin Flow analysis: views (with @Route), components, binders, grids, navigation, and security annotations (AnonymousAllowed, PermitAll, RolesAllowed). Extracts full view metadata including injected services, binder bindings, grid columns, and component hierarchies.",
                Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "vaadinRoot", Map.of("type", "string", "description", "Path to Vaadin source root")
                        ),
                        "required", List.of("vaadinRoot")
                ),
                this::handleAnalyzeVaadinFull
        ));

        tools.put("analyze_user_flow", new ToolHandler(
                "analyze_user_flow",
                "Analyze user navigation flows in Vaadin applications. Builds a graph of views and navigation edges from RouterLink, Anchor, UI.navigate(), setHref(), and layout navigation (addToNavbar, addToDrawer). Returns Mermaid flowchart.",
                Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "vaadinRoot", Map.of("type", "string", "description", "Path to Vaadin source root")
                        ),
                        "required", List.of("vaadinRoot")
                ),
                this::handleAnalyzeUserFlow
        ));

        tools.put("generate_json_report", new ToolHandler(
                "generate_json_report",
                "Generate a JSON report from drift analysis results. Outputs structured JSON to specified file path.",
                Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "backendRoot", Map.of("type", "string", "description", "Path to backend source root"),
                                "vaadinRoot", Map.of("type", "string", "description", "Path to Vaadin source root"),
                                "outputFile", Map.of("type", "string", "description", "Output JSON file path")
                        ),
                        "required", List.of("backendRoot", "vaadinRoot", "outputFile")
                ),
                this::handleGenerateJsonReport
        ));

        tools.put("analyze_platform", new ToolHandler(
                "analyze_platform",
                "Full platform analysis: builds backend/Vaadin projects, runs tests, executes all analyzers (drift, security, dataflow, navigation, OpenAPI), and collects coverage data. Returns comprehensive analysis result.",
                Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "backendRoot", Map.of("type", "string", "description", "Path to backend source root"),
                                "vaadinRoot", Map.of("type", "string", "description", "Path to Vaadin source root"),
                                "openApiSpec", Map.of("type", "string", "description", "Optional OpenAPI spec file path"),
                                "timeoutMinutes", Map.of("type", "integer", "description", "Build/test timeout in minutes", "default", 10)
                        ),
                        "required", List.of("backendRoot")
                ),
                this::handleAnalyzePlatform
        ));

        tools.put("build_project", new ToolHandler(
                "build_project",
                "Build a target project (Maven or Gradle). Compiles source code and returns build result with compiled class list.",
                Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "projectRoot", Map.of("type", "string", "description", "Path to project root"),
                                "cleanFirst", Map.of("type", "boolean", "description", "Run clean before compile", "default", false)
                        ),
                        "required", List.of("projectRoot")
                ),
                this::handleBuildProject
        ));

        tools.put("test_project", new ToolHandler(
                "test_project",
                "Run tests on a target project (Maven or Gradle). Returns test result with test class list.",
                Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "projectRoot", Map.of("type", "string", "description", "Path to project root")
                        ),
                        "required", List.of("projectRoot")
                ),
                this::handleTestProject
        ));

        tools.put("collect_coverage", new ToolHandler(
                "collect_coverage",
                "Collect JaCoCo coverage data from a target project. Returns paths to coverage execution data and reports.",
                Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "projectRoot", Map.of("type", "string", "description", "Path to project root")
                        ),
                        "required", List.of("projectRoot")
                ),
                this::handleCollectCoverage
        ));

        tools.put("trace_runtime", new ToolHandler(
                "trace_runtime",
                "Run a target application with the tracing agent attached. Captures method call traces with timing and exception data. Requires a pre-built agent JAR.",
                Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "projectRoot", Map.of("type", "string", "description", "Path to target project root"),
                                "agentJar", Map.of("type", "string", "description", "Path to tracing agent JAR"),
                                "mainClass", Map.of("type", "string", "description", "Main class to run"),
                                "outputFile", Map.of("type", "string", "description", "Output file for trace data"),
                                "jvmArgs", Map.of("type", "array", "items", Map.of("type", "string"), "description", "Additional JVM arguments"),
                                "timeoutMinutes", Map.of("type", "integer", "description", "Execution timeout in minutes", "default", 10)
                        ),
                        "required", List.of("projectRoot", "agentJar", "mainClass")
                ),
                this::handleTraceRuntime
        ));

        tools.put("trace_runtime_jar", new ToolHandler(
                "trace_runtime_jar",
                "Run a fat JAR with the tracing agent attached. Captures method call traces with timing and exception data.",
                Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "fatJar", Map.of("type", "string", "description", "Path to fat JAR"),
                                "agentJar", Map.of("type", "string", "description", "Path to tracing agent JAR"),
                                "outputFile", Map.of("type", "string", "description", "Output file for trace data"),
                                "jvmArgs", Map.of("type", "array", "items", Map.of("type", "string"), "description", "Additional JVM arguments"),
                                "timeoutMinutes", Map.of("type", "integer", "description", "Execution timeout in minutes", "default", 10)
                        ),
                        "required", List.of("fatJar", "agentJar")
                ),
                this::handleTraceRuntimeJar
        ));

        tools.put("test_vaadin_ui", new ToolHandler(
                "test_vaadin_ui",
                "Run Playwright-based smoke tests against a running Vaadin application. Tests navigation, view routing, forms, grids, accessibility, and responsive layout.",
                Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "baseUrl", Map.of("type", "string", "description", "Base URL of running Vaadin application"),
                                "headless", Map.of("type", "boolean", "description", "Run browser in headless mode", "default", true),
                                "timeoutSeconds", Map.of("type", "integer", "description", "Test timeout in seconds", "default", 30),
                                "browserArgs", Map.of("type", "array", "items", Map.of("type", "string"), "description", "Additional browser arguments")
                        ),
                        "required", List.of("baseUrl")
                ),
                this::handleTestVaadinUI
        ));

        tools.put("verify_cross_tier", new ToolHandler(
                "verify_cross_tier",
                "Cross-tier verification between Spring Boot backend endpoints and Vaadin frontend views. Checks endpoint-view mapping, navigation consistency, security alignment, and parameter matching.",
                Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "backendRoot", Map.of("type", "string", "description", "Path to backend source root"),
                                "vaadinRoot", Map.of("type", "string", "description", "Path to Vaadin source root")
                        ),
                        "required", List.of("backendRoot", "vaadinRoot")
                ),
                this::handleVerifyCrossTier
        ));

        tools.put("detect_dead_code", new ToolHandler(
                "detect_dead_code",
                "Analyze JaCoCo coverage reports to detect dead/uncovered code in target projects. Identifies classes, methods, and lines with zero coverage.",
                Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "projectRoot", Map.of("type", "string", "description", "Path to target project root"),
                                "jacocoReportPath", Map.of("type", "string", "description", "Optional custom path to jacoco.xml report")
                        ),
                        "required", List.of("projectRoot")
                ),
                this::handleDetectDeadCode
        ));

        tools.put("analyze_archunit", new ToolHandler(
                "analyze_archunit",
                "Run all ArchUnit architecture rules against a target project. Checks transaction enforcement, security authorization, repository query optimization, and layered architecture governance.",
                Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "projectRoot", Map.of("type", "string", "description", "Path to target project root")
                        ),
                        "required", List.of("projectRoot")
                ),
                this::handleAnalyzeArchUnit
        ));

        tools.put("analyze_archunit_transaction", new ToolHandler(
                "analyze_archunit_transaction",
                "Check transaction enforcement rules: state-changing endpoints must have @Transactional boundary, service state-changing methods must be transactional.",
                Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "projectRoot", Map.of("type", "string", "description", "Path to target project root")
                        ),
                        "required", List.of("projectRoot")
                ),
                this::handleAnalyzeArchUnitTransaction
        ));

        tools.put("analyze_archunit_security", new ToolHandler(
                "analyze_archunit_security",
                "Check security authorization rules: all endpoints must have security annotations, state-changing endpoints need role-based security, no permissive CORS.",
                Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "projectRoot", Map.of("type", "string", "description", "Path to target project root")
                        ),
                        "required", List.of("projectRoot")
                ),
                this::handleAnalyzeArchUnitSecurity
        ));

        tools.put("analyze_archunit_repository", new ToolHandler(
                "analyze_archunit_repository",
                "Check repository query optimization rules: no direct entity returns, findAll pagination, fetch joins, no SELECT *.",
                Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "projectRoot", Map.of("type", "string", "description", "Path to target project root")
                        ),
                        "required", List.of("projectRoot")
                ),
                this::handleAnalyzeArchUnitRepository
        ));

        tools.put("analyze_archunit_architecture", new ToolHandler(
                "analyze_archunit_architecture",
                "Check architecture governance rules: layered architecture, naming conventions, no field injection, no cycles, package structure.",
                Map.of(
                        "type", "object",
                        "properties", Map.of(
                                "projectRoot", Map.of("type", "string", "description", "Path to target project root")
                        ),
                        "required", List.of("projectRoot")
                ),
                this::handleAnalyzeArchUnitArchitecture
        ));
    }

    public void start() throws IOException {
        String line;
        while ((line = reader.readLine()) != null) {
            line = line.trim();
            if (line.isEmpty()) continue;

            try {
                handleRequest(line);
            } catch (Exception e) {
                e.printStackTrace(System.err);
                sendError(null, -32603, "Internal error: " + e.getMessage());
            }
        }
    }

    private void handleRequest(String json) throws Exception {
        ObjectNode request = (ObjectNode) mapper.readTree(json);
        String method = request.get("method").asText();
        JsonNode paramsNode = request.has("params") ? request.get("params") : mapper.createObjectNode();
        ObjectNode params = paramsNode.isObject() ? (ObjectNode) paramsNode : mapper.createObjectNode();
        JsonNode id = request.has("id") ? request.get("id") : null;

        try {
            switch (method) {
                case "initialize" -> handleInitialize(id, params);
                case "tools/list" -> handleToolsList(id);
                case "tools/call" -> handleToolsCall(id, params);
                case "notifications/initialized" -> {
                    initialized = true;
                }
                default -> sendError(id, -32601, "Method not found: " + method);
            }
        } catch (Exception e) {
            e.printStackTrace(System.err);
            sendError(id, -32603, "Exception: " + e.getClass().getName() + ": " + e.getMessage());
        }
    }

    private void handleInitialize(JsonNode id, ObjectNode params) {
        ObjectNode result = mapper.createObjectNode();
        result.put("protocolVersion", "2024-11-05");
        
        ObjectNode capabilities = mapper.createObjectNode();
        ObjectNode toolsCap = mapper.createObjectNode();
        toolsCap.put("listChanged", true);
        capabilities.set("tools", toolsCap);
        ObjectNode loggingCap = mapper.createObjectNode();
        capabilities.set("logging", loggingCap);
        result.set("capabilities", capabilities);

        ObjectNode serverInfo = mapper.createObjectNode();
        serverInfo.put("name", "vaadin-backend-drift-inspector");
        serverInfo.put("version", "1.0.0");
        result.set("serverInfo", serverInfo);

        result.put("instructions", "Vaadin Backend Drift Inspector - Analyzes Spring Boot + Vaadin projects for drift, security, navigation, and architecture.");

        sendResponse(id, result);
        initialized = true;
    }

    private void handleToolsList(JsonNode id) {
        ArrayNode toolsArray = mapper.createArrayNode();
        for (ToolHandler tool : tools.values()) {
            ObjectNode toolNode = mapper.createObjectNode();
            toolNode.put("name", tool.name);
            toolNode.put("description", tool.description);
            toolNode.set("inputSchema", mapper.valueToTree(tool.inputSchema));
            toolsArray.add(toolNode);
        }

        ObjectNode result = mapper.createObjectNode();
        result.set("tools", toolsArray);
        sendResponse(id, result);
    }

    private void handleToolsCall(JsonNode id, ObjectNode params) {
        String toolName = params.get("name").asText();
        ObjectNode arguments = params.has("arguments") ? (ObjectNode) params.get("arguments") : mapper.createObjectNode();

        ToolHandler handler = tools.get(toolName);
        if (handler == null) {
            sendError(id, -32602, "Unknown tool: " + toolName);
            return;
        }

        try {
            Map<String, Object> args = mapper.convertValue(arguments, Map.class);
            ToolResult result = handler.handler.apply(null, args);
            
            ObjectNode response = mapper.createObjectNode();
            ArrayNode contentArray = mapper.createArrayNode();
            for (TextContent content : result.content()) {
                ObjectNode contentNode = mapper.createObjectNode();
                contentNode.put("type", "text");
                contentNode.put("text", content.text());
                contentArray.add(contentNode);
            }
            response.set("content", contentArray);
            response.put("isError", result.isError());
            sendResponse(id, response);
        } catch (Exception e) {
            sendError(id, -32603, "Tool execution error: " + e.getMessage());
        }
    }

    private void sendResponse(JsonNode id, ObjectNode result) {
        ObjectNode response = mapper.createObjectNode();
        response.put("jsonrpc", "2.0");
        if (id != null) {
            response.set("id", id);
        }
        response.set("result", result);
        try {
            writer.println(mapper.writeValueAsString(response));
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new RuntimeException(e);
        }
    }

    private void sendError(JsonNode id, int code, String message) {
        ObjectNode response = mapper.createObjectNode();
        response.put("jsonrpc", "2.0");
        if (id != null) {
            response.set("id", id);
        }
        ObjectNode error = mapper.createObjectNode();
        error.put("code", code);
        error.put("message", message);
        response.set("error", error);
        try {
            writer.println(mapper.writeValueAsString(response));
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new RuntimeException(e);
        }
    }

    // Tool handlers
    private ToolResult handleAnalyzeDrift(Object exchange, Map<String, Object> args) {
        String backendRoot = (String) args.get("backendRoot");
        String vaadinRoot = (String) args.get("vaadinRoot");
        String configFile = (String) args.getOrDefault("configFile", "drift-inspector.yaml");

        DriftInspectorConfig config = ConfigLoader.load(Paths.get(configFile));
        DriftDetector detector = new DriftDetector(config);
        DriftReport report = detector.detect(Paths.get(backendRoot), Paths.get(vaadinRoot));

        StringBuilder sb = new StringBuilder();
        sb.append("=== Drift Report ===\n");
        sb.append("Orphaned Vaadin Bindings: ").append(report.orphanedVaadinBindings().size()).append("\n");
        sb.append("Missing UI for Backend Features: ").append(report.missingUiForBackendFeatures().size()).append("\n");
        sb.append("Structural Issues: ").append(report.structuralIssues().size()).append("\n");
        sb.append("Summary: ").append(report.summary()).append("\n\n");

        if (!report.orphanedVaadinBindings().isEmpty()) {
            sb.append("Orphaned Bindings:\n");
            report.orphanedVaadinBindings().forEach(b -> sb.append("  - ").append(b).append("\n"));
        }
        if (!report.missingUiForBackendFeatures().isEmpty()) {
            sb.append("\nMissing UI Features:\n");
            report.missingUiForBackendFeatures().forEach(f -> sb.append("  - ").append(f).append("\n"));
        }
        if (!report.structuralIssues().isEmpty()) {
            sb.append("\nStructural Issues:\n");
            report.structuralIssues().forEach(i -> sb.append("  - ").append(i).append("\n"));
        }

        return new ToolResult(List.of(new TextContent(sb.toString())), false);
    }

    private ToolResult handleAnalyzeDriftIncremental(Object exchange, Map<String, Object> args) {
        String backendRoot = (String) args.get("backendRoot");
        String vaadinRoot = (String) args.get("vaadinRoot");
        String configFile = (String) args.getOrDefault("configFile", "drift-inspector.yaml");
        String cacheDir = (String) args.getOrDefault("cacheDir", ".drift-cache");

        DriftInspectorConfig config = ConfigLoader.load(Paths.get(configFile));
        try (IncrementalAnalyzer analyzer = new IncrementalAnalyzer(Paths.get(cacheDir), config)) {
            DriftReport report = analyzer.analyzeIncremental(Paths.get(backendRoot), Paths.get(vaadinRoot));

            StringBuilder sb = new StringBuilder();
            sb.append("=== Incremental Drift Report ===\n");
            sb.append("Orphaned Vaadin Bindings: ").append(report.orphanedVaadinBindings().size()).append("\n");
            sb.append("Missing UI for Backend Features: ").append(report.missingUiForBackendFeatures().size()).append("\n");
            sb.append("Structural Issues: ").append(report.structuralIssues().size()).append("\n");
            sb.append("Summary: ").append(report.summary()).append("\n");

return new ToolResult(List.of(new TextContent(sb.toString())), false);
        } catch (Exception e) {
            return new ToolResult(List.of(new TextContent("Error: " + e.getMessage())), true);
        }
    }

    private ToolResult handleGenerateCapabilityMap(Object exchange, Map<String, Object> args) {
        String backendRoot = (String) args.get("backendRoot");
        String vaadinRoot = (String) args.get("vaadinRoot");

        CapabilityMapAnalyzer analyzer = new CapabilityMapAnalyzer(Paths.get(backendRoot), Paths.get(vaadinRoot));
        CapabilityMapReport report = analyzer.analyze(Paths.get(backendRoot), Paths.get(vaadinRoot));
        String mermaid = analyzer.toC4Mermaid(report);

        return new ToolResult(List.of(new TextContent(mermaid)), false);
    }

    private ToolResult handleSecurityScan(Object exchange, Map<String, Object> args) {
        String backendRoot = (String) args.get("backendRoot");

        SecurityIntentAnalyzer analyzer = new SecurityIntentAnalyzer(Paths.get(backendRoot));
        SecurityIntentReport report = analyzer.analyze(Paths.get(backendRoot));

        StringBuilder sb = new StringBuilder();
        sb.append("=== Security Scan Report ===\n");
        sb.append("Total findings: ").append(report.getTotalFindings()).append("\n");
        sb.append("Critical: ").append(report.getCriticalCount()).append("\n");
        sb.append("High: ").append(report.getHighCount()).append("\n");
        sb.append("Medium: ").append(report.getMediumCount()).append("\n");
        sb.append("Low: ").append(report.getLowCount()).append("\n\n");

        report.getFindings().forEach(f -> {
            sb.append("[").append(f.getSeverity()).append("] ")
              .append(f.getClassName()).append(".").append(f.getMethodName())
              .append(" - ").append(f.getDescription()).append("\n");
        });

        return new ToolResult(List.of(new TextContent(sb.toString())), false);
    }

    private ToolResult handleAnalyzeNavigation(Object exchange, Map<String, Object> args) {
        String vaadinRoot = (String) args.get("vaadinRoot");

        NavigationAnalyzer analyzer = new NavigationAnalyzer();
        NavigationReport report = analyzer.analyze(Paths.get(vaadinRoot));

        StringBuilder sb = new StringBuilder();
        sb.append("=== Navigation Analysis Report ===\n");
        sb.append("Total pages: ").append(report.getTotalPages()).append("\n");
        sb.append("Pages with navigation: ").append(report.getPagesWithNavigation()).append("\n");
        sb.append("Pages with professional layout: ").append(report.getPagesWithProfessionalLayout()).append("\n");
        sb.append("Pages with responsive layout: ").append(report.getPagesWithResponsiveLayout()).append("\n");
        sb.append("Pages with theming: ").append(report.getPagesWithTheming()).append("\n");
        sb.append("Total interactive elements: ").append(report.getTotalInteractiveElements()).append("\n");
        sb.append("Total navigation components: ").append(report.getTotalNavigationComponents()).append("\n");

        return new ToolResult(List.of(new TextContent(sb.toString())), false);
    }

    private ToolResult handleAnalyzeDataflow(Object exchange, Map<String, Object> args) {
        String backendRoot = (String) args.get("backendRoot");
        String vaadinRoot = (String) args.get("vaadinRoot");

        DataFlowAnalyzer analyzer = new DataFlowAnalyzer(Paths.get(backendRoot), Paths.get(vaadinRoot));
        DataFlowReport report = analyzer.analyze(Paths.get(backendRoot), Paths.get(vaadinRoot));

        StringBuilder sb = new StringBuilder();
        sb.append("=== Data Flow Analysis Report ===\n");
        sb.append("Total traces: ").append(report.getTotalTraces()).append("\n");
        sb.append("Total issues: ").append(report.getTotalIssues()).append("\n");
        sb.append("Critical: ").append(report.getCriticalCount()).append("\n");
        sb.append("High: ").append(report.getHighCount()).append("\n");
        sb.append("Medium: ").append(report.getMediumCount()).append("\n");
        sb.append("Low: ").append(report.getLowCount()).append("\n\n");

        sb.append("Issues by type:\n");
        report.getIssuesByType().forEach((type, count) -> sb.append("  ").append(type).append(": ").append(count).append("\n"));
        sb.append("\nIssues by severity:\n");
        report.getIssuesBySeverity().forEach((sev, count) -> sb.append("  ").append(sev).append(": ").append(count).append("\n"));

        if (!report.getIssues().isEmpty()) {
            sb.append("\nTop issues:\n");
            report.getIssues().stream()
                .limit(20)
                .forEach(i -> sb.append("  [").append(i.getSeverity()).append("] ")
                    .append(i.getType()).append(" - ").append(i.getLocation())
                    .append(": ").append(i.getDescription()).append("\n"));
        }

        return new ToolResult(List.of(new TextContent(sb.toString())), false);
    }

    private ToolResult handleAnalyzeOpenApi(Object exchange, Map<String, Object> args) {
        String backendRoot = (String) args.get("backendRoot");
        String specFile = (String) args.getOrDefault("specFile", "");

        OpenApiAnalyzer analyzer = new OpenApiAnalyzer();
        OpenApiSpec spec;

        if (!specFile.isEmpty()) {
            spec = analyzer.analyze(Paths.get(specFile));
        } else {
            spec = analyzer.analyze(Paths.get(backendRoot), Paths.get(backendRoot));
        }

        StringBuilder sb = new StringBuilder();
        sb.append("=== OpenAPI Analysis Report ===\n");
        sb.append("OpenAPI Version: ").append(spec.openApiVersion()).append("\n");
        sb.append("Title: ").append(spec.infoTitle()).append("\n");
        sb.append("Version: ").append(spec.infoVersion()).append("\n");
        sb.append("Base Path: ").append(spec.basePath()).append("\n");
        sb.append("Total Endpoints: ").append(spec.endpoints().size()).append("\n");
        sb.append("Total Schemas: ").append(spec.schemas().size()).append("\n");
        sb.append("Security Schemes: ").append(spec.securitySchemes().size()).append("\n");
        sb.append("Global Security: ").append(spec.globalSecurityRequirements().size()).append("\n\n");

        sb.append("Endpoints:\n");
        for (var endpoint : spec.endpoints()) {
            sb.append("  ").append(endpoint.httpMethod()).append(" ").append(endpoint.path()).append("\n");
            if (!endpoint.operationId().isEmpty()) {
                sb.append("    operationId: ").append(endpoint.operationId()).append("\n");
            }
            if (!endpoint.summary().isEmpty()) {
                sb.append("    summary: ").append(endpoint.summary()).append("\n");
            }
            if (!endpoint.parameters().isEmpty()) {
                sb.append("    parameters: ").append(endpoint.parameters().size()).append("\n");
            }
            if (!endpoint.tags().isEmpty()) {
                sb.append("    tags: ").append(String.join(", ", endpoint.tags())).append("\n");
            }
        }

        if (!spec.schemas().isEmpty()) {
            sb.append("\nSchemas:\n");
            spec.schemas().keySet().stream().limit(20).forEach(k -> sb.append("  - ").append(k).append("\n"));
            if (spec.schemas().size() > 20) {
                sb.append("  ... and ").append(spec.schemas().size() - 20).append(" more\n");
            }
        }

        return new ToolResult(List.of(new TextContent(sb.toString())), false);
    }

    private ToolResult handleAnalyzeOpenApiDrift(Object exchange, Map<String, Object> args) {
        String backendRoot = (String) args.get("backendRoot");
        String vaadinRoot = (String) args.get("vaadinRoot");

        BackendAnalyzer backendAnalyzer = new BackendAnalyzer(Paths.get(backendRoot));
        BackendModel backendModel = backendAnalyzer.analyze(Paths.get(backendRoot));

        OpenApiAnalyzer openApiAnalyzer = new OpenApiAnalyzer();
        OpenApiSpec openApiSpec = openApiAnalyzer.analyze(Paths.get(backendRoot), Paths.get(backendRoot));

        VaadinAnalyzer vaadinAnalyzer = new VaadinAnalyzer();
        VaadinModel vaadinModel = vaadinAnalyzer.analyze(Paths.get(vaadinRoot));

        OpenApiDriftAnalyzer driftAnalyzer = new OpenApiDriftAnalyzer();
        List<OpenApiDrift> drifts = driftAnalyzer.analyze(backendModel, openApiSpec, vaadinModel);

        OpenApiDriftReport report = OpenApiDriftReport.fromDrifts(drifts);

        StringBuilder sb = new StringBuilder();
        sb.append("=== OpenAPI Drift Analysis Report ===\n");
        sb.append("Total drifts: ").append(report.totalDrifts()).append("\n");
        sb.append("Critical: ").append(report.criticalCount()).append("\n");
        sb.append("High: ").append(report.highCount()).append("\n");
        sb.append("Medium: ").append(report.mediumCount()).append("\n");
        sb.append("Low: ").append(report.lowCount()).append("\n");
        sb.append("Info: ").append(report.infoCount()).append("\n\n");

        sb.append("Drifts by type:\n");
        report.driftsByType().forEach((type, count) -> sb.append("  ").append(type).append(": ").append(count).append("\n"));

        if (!report.drifts().isEmpty()) {
            sb.append("\nDrifts:\n");
            for (var drift : report.drifts()) {
                sb.append("  [").append(drift.severity()).append("] ")
                    .append(drift.type()).append(" - ").append(drift.location())
                    .append(": ").append(drift.description()).append("\n");
                if (!drift.recommendation().isEmpty()) {
                    sb.append("    Recommendation: ").append(drift.recommendation()).append("\n");
                }
                if (!drift.controllerEndpoint().isEmpty()) {
                    sb.append("    Controller: ").append(drift.controllerEndpoint()).append("\n");
                }
                if (!drift.openApiPath().isEmpty()) {
                    sb.append("    OpenAPI: ").append(drift.openApiPath()).append("\n");
                }
                if (!drift.vaadinPath().isEmpty()) {
                    sb.append("    Vaadin: ").append(drift.vaadinPath()).append("\n");
                }
            }
        }

        return new ToolResult(List.of(new TextContent(sb.toString())), false);
    }

    private ToolResult handleAnalyzeBackend(Object exchange, Map<String, Object> args) {
        String backendRoot = (String) args.get("backendRoot");

        BackendAnalyzer analyzer = new BackendAnalyzer(Paths.get(backendRoot));
        BackendModel model = analyzer.analyze(Paths.get(backendRoot));

        StringBuilder sb = new StringBuilder();
        sb.append("=== Backend Analysis Report ===\n");
        sb.append("Controller Endpoints: ").append(model.endpoints().size()).append("\n");
        sb.append("Service Methods: ").append(model.serviceMethods().size()).append("\n");
        sb.append("Repository Methods: ").append(model.repositoryMethods().size()).append("\n");
        sb.append("Entity Fields: ").append(model.entityFields().size()).append("\n");
        sb.append("DTOs: ").append(model.dtos().size()).append("\n");
        sb.append("Enums: ").append(model.enums().size()).append("\n\n");

        sb.append("Controller Endpoints:\n");
        for (var ep : model.endpoints()) {
            sb.append("  ").append(ep.httpMethod()).append(" ").append(ep.path()).append("\n");
            sb.append("    Controller: ").append(ep.controllerClass()).append(".").append(ep.methodName()).append("\n");
            sb.append("    Return Type: ").append(ep.returnType()).append("\n");
            sb.append("    Service Called: ").append(ep.serviceCalled()).append("\n");
            if (!ep.preAuthorizeExpression().isEmpty()) {
                sb.append("    @PreAuthorize: ").append(ep.preAuthorizeExpression()).append("\n");
            }
            if (!ep.postAuthorizeExpression().isEmpty()) {
                sb.append("    @PostAuthorize: ").append(ep.postAuthorizeExpression()).append("\n");
            }
            if (!ep.securedRoles().isEmpty()) {
                sb.append("    @Secured: ").append(String.join(", ", ep.securedRoles())).append("\n");
            }
            if (!ep.rolesAllowed().isEmpty()) {
                sb.append("    @RolesAllowed: ").append(String.join(", ", ep.rolesAllowed())).append("\n");
            }
            if (!ep.parameterTypes().isEmpty()) {
                sb.append("    Parameters: ").append(ep.parameterTypes().size()).append("\n");
            }
        }

        if (!model.serviceMethods().isEmpty()) {
            sb.append("\nService Methods:\n");
            for (var svc : model.serviceMethods()) {
                sb.append("  ").append(svc.serviceClass()).append(".").append(svc.methodName()).append("\n");
                sb.append("    Return: ").append(svc.returnType()).append("\n");
                sb.append("    Params: ").append(svc.parameterTypes().size()).append("\n");
                if (!svc.calledMethods().isEmpty()) {
                    sb.append("    Calls: ").append(String.join(", ", svc.calledMethods())).append("\n");
                }
            }
        }

        if (!model.repositoryMethods().isEmpty()) {
            sb.append("\nRepository Methods:\n");
            for (var repo : model.repositoryMethods()) {
                sb.append("  ").append(repo.repositoryInterface()).append(".").append(repo.methodName()).append("\n");
                sb.append("    Return: ").append(repo.returnType()).append("\n");
                sb.append("    Query Type: ").append(repo.queryType()).append("\n");
                if (!repo.queryValue().isEmpty()) {
                    sb.append("    Query: ").append(repo.queryValue()).append("\n");
                }
            }
        }

        if (!model.dtos().isEmpty()) {
            sb.append("\nDTOs:\n");
            for (var dto : model.dtos()) {
                sb.append("  ").append(dto.className()).append(" (").append(dto.fields().size()).append(" fields)\n");
            }
        }

        return new ToolResult(List.of(new TextContent(sb.toString())), false);
    }

    private ToolResult handleAnalyzeVaadinFull(Object exchange, Map<String, Object> args) {
        String vaadinRoot = (String) args.get("vaadinRoot");

        VaadinAnalyzer analyzer = new VaadinAnalyzer();
        VaadinModel model = analyzer.analyze(Paths.get(vaadinRoot));

        StringBuilder sb = new StringBuilder();
        sb.append("=== Vaadin Full Analysis Report ===\n");
        sb.append("Views: ").append(model.views().size()).append("\n");
        sb.append("Components: ").append(model.components().size()).append("\n");
        sb.append("Binders: ").append(model.binders().size()).append("\n");
        sb.append("Grids: ").append(model.grids().size()).append("\n");
        sb.append("Navigation Items: ").append(model.navigation().size()).append("\n\n");

        sb.append("Views:\n");
        for (var view : model.views()) {
            sb.append("  ").append(view.viewClass()).append(" -> ").append(view.routePath()).append("\n");
            sb.append("    Injected Services: ").append(view.injectedServices().size()).append("\n");
            sb.append("    Binder Fields: ").append(view.binderFields().size()).append("\n");
            sb.append("    Grid Fields: ").append(view.gridFields().size()).append("\n");
            sb.append("    Component Fields: ").append(view.componentFields().size()).append("\n");
            if (!view.securityAnnotations().isEmpty()) {
                sb.append("    Security: ").append(String.join(", ", view.securityAnnotations())).append("\n");
            }
            if (!view.rolesAllowed().isEmpty()) {
                sb.append("    Roles Allowed: ").append(String.join(", ", view.rolesAllowed())).append("\n");
            }
            if (view.anonymousAllowed()) {
                sb.append("    @AnonymousAllowed: true\n");
            }
            if (view.permitAll()) {
                sb.append("    @PermitAll: true\n");
            }
        }

        if (!model.components().isEmpty()) {
            sb.append("\nComponents:\n");
            for (var comp : model.components()) {
                sb.append("  ").append(comp.componentClass()).append(" (").append(comp.componentType()).append(")\n");
                sb.append("    Injected: ").append(comp.injectedServices().size()).append("\n");
                sb.append("    Event Handlers: ").append(comp.eventHandlers().size()).append("\n");
            }
        }

        if (!model.binders().isEmpty()) {
            sb.append("\nBinders:\n");
            for (var binder : model.binders()) {
                sb.append("  ").append(binder.viewClass()).append(".").append(binder.binderFieldName()).append(" -> ").append(binder.beanType()).append("\n");
                sb.append("    Bindings: ").append(binder.bindings().size()).append("\n");
            }
        }

        if (!model.grids().isEmpty()) {
            sb.append("\nGrids:\n");
            for (var grid : model.grids()) {
                sb.append("  ").append(grid.viewClass()).append(".").append(grid.gridFieldName()).append(" -> ").append(grid.itemType()).append("\n");
                sb.append("    Columns: ").append(grid.columns().size()).append("\n");
            }
        }

        return new ToolResult(List.of(new TextContent(sb.toString())), false);
    }

    private ToolResult handleAnalyzeUserFlow(Object exchange, Map<String, Object> args) {
        String vaadinRoot = (String) args.get("vaadinRoot");

        UserFlowAnalyzer analyzer = new UserFlowAnalyzer();
        UserFlowReport report = analyzer.analyze(Paths.get(vaadinRoot));

        StringBuilder sb = new StringBuilder();
        sb.append("=== User Flow Analysis Report ===\n");
        sb.append("Total nodes (views): ").append(report.getTotalNodes()).append("\n");
        sb.append("Total edges (navigation): ").append(report.getTotalEdges()).append("\n");
        sb.append("Static edges: ").append(report.getStaticEdges()).append("\n\n");

        sb.append("Nodes:\n");
        for (var node : report.getNodes()) {
            sb.append("  ").append(node.getId()).append(" (").append(node.getLabel()).append(")\n");
        }

        sb.append("\nEdges:\n");
        for (var edge : report.getEdges()) {
            sb.append("  ").append(edge.from()).append(" --> ").append(edge.to());
            if (edge.isDynamic()) {
                sb.append(" (dynamic)");
            }
            sb.append("\n");
        }

        sb.append("\n--- Mermaid Flowchart ---\n");
        sb.append(report.toMermaid());

        return new ToolResult(List.of(new TextContent(sb.toString())), false);
    }

    private ToolResult handleGenerateJsonReport(Object exchange, Map<String, Object> args) {
        String backendRoot = (String) args.get("backendRoot");
        String vaadinRoot = (String) args.get("vaadinRoot");
        String outputFile = (String) args.get("outputFile");

        try {
            DriftInspectorConfig config = ConfigLoader.load(Paths.get("drift-inspector.yaml"));
            DriftDetector detector = new DriftDetector(config);
            DriftReport report = detector.detect(Paths.get(backendRoot), Paths.get(vaadinRoot));

            JsonReportGenerator generator = new JsonReportGenerator();
            generator.generate(report, Paths.get(outputFile));

            StringBuilder sb = new StringBuilder();
            sb.append("=== JSON Report Generated ===\n");
            sb.append("Output file: ").append(outputFile).append("\n");
            sb.append("Orphaned Bindings: ").append(report.orphanedVaadinBindings().size()).append("\n");
            sb.append("Missing UI Features: ").append(report.missingUiForBackendFeatures().size()).append("\n");
            sb.append("Structural Issues: ").append(report.structuralIssues().size()).append("\n");

            return new ToolResult(List.of(new TextContent(sb.toString())), false);
        } catch (Exception e) {
            return new ToolResult(List.of(new TextContent("Error generating JSON report: " + e.getMessage())), true);
        }
    }

    private ToolResult handleAnalyzePlatform(Object exchange, Map<String, Object> args) {
        String backendRoot = (String) args.get("backendRoot");
        String vaadinRoot = (String) args.getOrDefault("vaadinRoot", "");
        String openApiSpec = (String) args.getOrDefault("openApiSpec", "");
        Integer timeoutMinutes = (Integer) args.getOrDefault("timeoutMinutes", 10);

        try {
            PlatformAnalyzer.Builder builder = PlatformAnalyzer.forBackend(Paths.get(backendRoot));
            if (!vaadinRoot.isEmpty()) {
                builder.vaadinRoot(Paths.get(vaadinRoot));
            }
            if (!openApiSpec.isEmpty()) {
                builder.openApiSpec(Paths.get(openApiSpec));
            }
            builder.timeout(java.time.Duration.ofMinutes(timeoutMinutes));

            PlatformAnalyzer analyzer = builder.build();
            PlatformAnalysisResult result = analyzer.analyze();

            StringBuilder sb = new StringBuilder();
            sb.append("=== Platform Analysis Result ===\n");
            sb.append("Success: ").append(result.success()).append("\n");
            sb.append("Duration: ").append(result.duration().toMillis()).append(" ms\n");
            if (result.errorMessage() != null) {
                sb.append("Error: ").append(result.errorMessage()).append("\n");
            }
            sb.append("\nResults collected:\n");
            result.results().forEach((key, value) -> {
                sb.append("  ").append(key).append(": ").append(value.getClass().getSimpleName()).append("\n");
            });

            return new ToolResult(List.of(new TextContent(sb.toString())), !result.success());
        } catch (Exception e) {
            return new ToolResult(List.of(new TextContent("Error in platform analysis: " + e.getMessage())), true);
        }
    }

    private ToolResult handleBuildProject(Object exchange, Map<String, Object> args) {
        String projectRoot = (String) args.get("projectRoot");
        Boolean cleanFirst = (Boolean) args.getOrDefault("cleanFirst", false);

        try {
            Optional<TargetProject> projectOpt = TargetProject.discover(Paths.get(projectRoot));
            if (projectOpt.isEmpty()) {
                return new ToolResult(List.of(new TextContent("No recognized build system found at: " + projectRoot)), true);
            }

            TargetProject project = projectOpt.get();
            ProjectBuilder builder = project.builder();

            BuildResult result;
            if (cleanFirst) {
                result = builder.cleanCompile();
            } else {
                result = builder.compile();
            }

            StringBuilder sb = new StringBuilder();
            sb.append("=== Build Result ===\n");
            sb.append("Project: ").append(project.name()).append(" (").append(project.buildSystem()).append(")\n");
            sb.append("Success: ").append(result.success()).append("\n");
            sb.append("Exit code: ").append(result.exitCode()).append("\n");
            sb.append("Duration: ").append(result.duration().toMillis()).append(" ms\n");
            sb.append("Compiled classes: ").append(result.compiledClasses().size()).append("\n");
            if (!result.success()) {
                sb.append("Error: ").append(result.stderr()).append("\n");
            }

            return new ToolResult(List.of(new TextContent(sb.toString())), !result.success());
        } catch (Exception e) {
            return new ToolResult(List.of(new TextContent("Error building project: " + e.getMessage())), true);
        }
    }

    private ToolResult handleTestProject(Object exchange, Map<String, Object> args) {
        String projectRoot = (String) args.get("projectRoot");

        try {
            Optional<TargetProject> projectOpt = TargetProject.discover(Paths.get(projectRoot));
            if (projectOpt.isEmpty()) {
                return new ToolResult(List.of(new TextContent("No recognized build system found at: " + projectRoot)), true);
            }

            TargetProject project = projectOpt.get();
            BuildResult result = project.builder().test();

            StringBuilder sb = new StringBuilder();
            sb.append("=== Test Result ===\n");
            sb.append("Project: ").append(project.name()).append(" (").append(project.buildSystem()).append(")\n");
            sb.append("Success: ").append(result.success()).append("\n");
            sb.append("Exit code: ").append(result.exitCode()).append("\n");
            sb.append("Duration: ").append(result.duration().toMillis()).append(" ms\n");
            sb.append("Test classes: ").append(result.testClasses().size()).append("\n");
            if (!result.success()) {
                sb.append("Error: ").append(result.stderr()).append("\n");
            }

            return new ToolResult(List.of(new TextContent(sb.toString())), !result.success());
        } catch (Exception e) {
            return new ToolResult(List.of(new TextContent("Error running tests: " + e.getMessage())), true);
        }
    }

    private ToolResult handleCollectCoverage(Object exchange, Map<String, Object> args) {
        String projectRoot = (String) args.get("projectRoot");

        try {
            Path root = Paths.get(projectRoot);
            StringBuilder sb = new StringBuilder();
            sb.append("=== Coverage Collection ===\n");
            sb.append("Project: ").append(projectRoot).append("\n\n");

            Path jacocoExec = root.resolve("target/jacoco.exec");
            if (java.nio.file.Files.exists(jacocoExec)) {
                sb.append("JaCoCo exec: ").append(jacocoExec).append(" (exists)\n");
            } else {
                sb.append("JaCoCo exec: not found\n");
            }

            Path jacocoXml = root.resolve("target/site/jacoco/jacoco.xml");
            if (java.nio.file.Files.exists(jacocoXml)) {
                sb.append("JaCoCo XML: ").append(jacocoXml).append(" (exists)\n");
            } else {
                sb.append("JaCoCo XML: not found\n");
            }

            Path jacocoHtml = root.resolve("target/site/jacoco/index.html");
            if (java.nio.file.Files.exists(jacocoHtml)) {
                sb.append("JaCoCo HTML: ").append(jacocoHtml).append(" (exists)\n");
            } else {
                sb.append("JaCoCo HTML: not found\n");
            }

            return new ToolResult(List.of(new TextContent(sb.toString())), false);
        } catch (Exception e) {
            return new ToolResult(List.of(new TextContent("Error collecting coverage: " + e.getMessage())), true);
        }
    }

    private ToolResult handleTraceRuntime(Object exchange, Map<String, Object> args) {
        String projectRoot = (String) args.get("projectRoot");
        String agentJar = (String) args.get("agentJar");
        String mainClass = (String) args.get("mainClass");
        String outputFile = (String) args.getOrDefault("outputFile", "");
        @SuppressWarnings("unchecked")
        List<String> jvmArgs = (List<String>) args.getOrDefault("jvmArgs", List.of());
        Integer timeoutMinutes = (Integer) args.getOrDefault("timeoutMinutes", 10);

        try {
            TracingRunner runner = new TracingRunner.Builder()
                .targetProjectRoot(Paths.get(projectRoot))
                .agentJar(Paths.get(agentJar))
                .outputFile(outputFile.isEmpty() ? null : Paths.get(outputFile))
                .jvmArgs(jvmArgs)
                .timeout(java.time.Duration.ofMinutes(timeoutMinutes))
                .build();

            BuildResult result = runner.runWithTracing(mainClass);

            StringBuilder sb = new StringBuilder();
            sb.append("=== Runtime Trace Result ===\n");
            sb.append("Success: ").append(result.success()).append("\n");
            sb.append("Exit code: ").append(result.exitCode()).append("\n");
            sb.append("Duration: ").append(result.duration().toMillis()).append(" ms\n");
            if (!result.success()) {
                sb.append("Error: ").append(result.stderr()).append("\n");
            }

            // Show trace output location
            Path traceOutput = outputFile.isEmpty() ? 
                Paths.get(projectRoot).resolve("tracing-output.jsonl") : 
                Paths.get(outputFile);
            sb.append("Trace output: ").append(traceOutput).append("\n");

            return new ToolResult(List.of(new TextContent(sb.toString())), !result.success());
        } catch (Exception e) {
            return new ToolResult(List.of(new TextContent("Error running trace: " + e.getMessage())), true);
        }
    }

    private ToolResult handleTraceRuntimeJar(Object exchange, Map<String, Object> args) {
        String fatJar = (String) args.get("fatJar");
        String agentJar = (String) args.get("agentJar");
        String outputFile = (String) args.getOrDefault("outputFile", "");
        @SuppressWarnings("unchecked")
        List<String> jvmArgs = (List<String>) args.getOrDefault("jvmArgs", List.of());
        Integer timeoutMinutes = (Integer) args.getOrDefault("timeoutMinutes", 10);

        try {
            TracingRunner runner = new TracingRunner.Builder()
                .targetProjectRoot(Paths.get(fatJar).getParent())
                .agentJar(Paths.get(agentJar))
                .outputFile(outputFile.isEmpty() ? null : Paths.get(outputFile))
                .jvmArgs(jvmArgs)
                .timeout(java.time.Duration.ofMinutes(timeoutMinutes))
                .build();

            BuildResult result = runner.runWithTracingAndJar(Paths.get(fatJar));

            StringBuilder sb = new StringBuilder();
            sb.append("=== Runtime Trace Result (Fat JAR) ===\n");
            sb.append("Success: ").append(result.success()).append("\n");
            sb.append("Exit code: ").append(result.exitCode()).append("\n");
            sb.append("Duration: ").append(result.duration().toMillis()).append(" ms\n");
            if (!result.success()) {
                sb.append("Error: ").append(result.stderr()).append("\n");
            }

            Path traceOutput = outputFile.isEmpty() ? 
                Paths.get(fatJar).getParent().resolve("tracing-output.jsonl") : 
                Paths.get(outputFile);
            sb.append("Trace output: ").append(traceOutput).append("\n");

            return new ToolResult(List.of(new TextContent(sb.toString())), !result.success());
        } catch (Exception e) {
            return new ToolResult(List.of(new TextContent("Error running trace: " + e.getMessage())), true);
        }
    }

    private ToolResult handleTestVaadinUI(Object exchange, Map<String, Object> args) {
        String baseUrl = (String) args.get("baseUrl");
        Boolean headless = (Boolean) args.getOrDefault("headless", true);
        Integer timeoutSeconds = (Integer) args.getOrDefault("timeoutSeconds", 30);
        @SuppressWarnings("unchecked")
        List<String> browserArgs = (List<String>) args.getOrDefault("browserArgs", List.of());

        try {
            VaadinUITester tester = new VaadinUITester.Builder()
                .baseUrl(baseUrl)
                .headless(headless)
                .timeout(java.time.Duration.ofSeconds(timeoutSeconds))
                .browserArgs(browserArgs)
                .build();

            VaadinUITestResult result = tester.runSmokeTests();

            return new ToolResult(List.of(new TextContent(result.toSummary())), result.failed() > 0);
        } catch (Exception e) {
            return new ToolResult(List.of(new TextContent("Error running Vaadin UI tests: " + e.getMessage())), true);
        }
    }

    private ToolResult handleVerifyCrossTier(Object exchange, Map<String, Object> args) {
        String backendRoot = (String) args.get("backendRoot");
        String vaadinRoot = (String) args.get("vaadinRoot");

        try {
            // Analyze backend
            com.backendmcp.backend.BackendAnalyzer backendAnalyzer = new com.backendmcp.backend.BackendAnalyzer(Paths.get(backendRoot));
            com.backendmcp.backend.BackendModel backendModel = backendAnalyzer.analyze(Paths.get(backendRoot));

            // Analyze Vaadin
            com.backendmcp.vaadin.VaadinAnalyzer vaadinAnalyzer = new com.backendmcp.vaadin.VaadinAnalyzer();
            com.backendmcp.vaadin.VaadinModel vaadinModel = vaadinAnalyzer.analyze(Paths.get(vaadinRoot));

            // Run cross-tier verification
            CrossTierVerifier verifier = new CrossTierVerifier.Builder()
                .backendModel(backendModel)
                .vaadinModel(vaadinModel)
                .build();

            CrossTierVerificationReport report = verifier.verify();

            return new ToolResult(List.of(new TextContent(report.toSummary())), report.issueCount() > 0);
        } catch (Exception e) {
            return new ToolResult(List.of(new TextContent("Error running cross-tier verification: " + e.getMessage())), true);
        }
    }

    private ToolResult handleDetectDeadCode(Object exchange, Map<String, Object> args) {
        String projectRoot = (String) args.get("projectRoot");
        String jacocoReportPath = (String) args.getOrDefault("jacocoReportPath", "");

        try {
            Optional<TargetProject> projectOpt = TargetProject.discover(Paths.get(projectRoot));
            if (projectOpt.isEmpty()) {
                return new ToolResult(List.of(new TextContent("No recognized build system found at: " + projectRoot)), true);
            }

            TargetProject project = projectOpt.get();
            DeadCodeDetector detector;
            
            if (!jacocoReportPath.isEmpty()) {
                detector = new DeadCodeDetector.Builder()
                    .project(project)
                    .jacocoReportPath(Paths.get(jacocoReportPath))
                    .build();
            } else {
                detector = new DeadCodeDetector.Builder()
                    .project(project)
                    .build();
            }

            DeadCodeReport report = detector.analyze();

            return new ToolResult(List.of(new TextContent(report.toSummary())), report.hasError() || report.deadClassCount() > 0);
        } catch (Exception e) {
            return new ToolResult(List.of(new TextContent("Error detecting dead code: " + e.getMessage())), true);
        }
    }

    private ToolResult handleAnalyzeArchUnit(Object exchange, Map<String, Object> args) {
        String projectRoot = (String) args.get("projectRoot");

        try {
            ArchUnitAnalyzer analyzer = new ArchUnitAnalyzer();
            ArchUnitResult result = analyzer.analyze(Paths.get(projectRoot));
            return new ToolResult(List.of(new TextContent(analyzer.toSummary(result))), result.totalViolations() > 0);
        } catch (Exception e) {
            return new ToolResult(List.of(new TextContent("Error running ArchUnit analysis: " + e.getMessage())), true);
        }
    }

    private ToolResult handleAnalyzeArchUnitTransaction(Object exchange, Map<String, Object> args) {
        String projectRoot = (String) args.get("projectRoot");

        try {
            ArchUnitAnalyzer analyzer = new ArchUnitAnalyzer();
            ArchUnitResult result = analyzer.analyzeCategory(Paths.get(projectRoot), "transaction");
            return new ToolResult(List.of(new TextContent(analyzer.toSummary(result))), result.totalViolations() > 0);
        } catch (Exception e) {
            return new ToolResult(List.of(new TextContent("Error running ArchUnit transaction analysis: " + e.getMessage())), true);
        }
    }

    private ToolResult handleAnalyzeArchUnitSecurity(Object exchange, Map<String, Object> args) {
        String projectRoot = (String) args.get("projectRoot");

        try {
            ArchUnitAnalyzer analyzer = new ArchUnitAnalyzer();
            ArchUnitResult result = analyzer.analyzeCategory(Paths.get(projectRoot), "security");
            return new ToolResult(List.of(new TextContent(analyzer.toSummary(result))), result.totalViolations() > 0);
        } catch (Exception e) {
            return new ToolResult(List.of(new TextContent("Error running ArchUnit security analysis: " + e.getMessage())), true);
        }
    }

    private ToolResult handleAnalyzeArchUnitRepository(Object exchange, Map<String, Object> args) {
        String projectRoot = (String) args.get("projectRoot");

        try {
            ArchUnitAnalyzer analyzer = new ArchUnitAnalyzer();
            ArchUnitResult result = analyzer.analyzeCategory(Paths.get(projectRoot), "repository");
            return new ToolResult(List.of(new TextContent(analyzer.toSummary(result))), result.totalViolations() > 0);
        } catch (Exception e) {
            return new ToolResult(List.of(new TextContent("Error running ArchUnit repository analysis: " + e.getMessage())), true);
        }
    }

    private ToolResult handleAnalyzeArchUnitArchitecture(Object exchange, Map<String, Object> args) {
        String projectRoot = (String) args.get("projectRoot");

        try {
            ArchUnitAnalyzer analyzer = new ArchUnitAnalyzer();
            ArchUnitResult result = analyzer.analyzeCategory(Paths.get(projectRoot), "architecture");
            return new ToolResult(List.of(new TextContent(analyzer.toSummary(result))), result.totalViolations() > 0);
        } catch (Exception e) {
            return new ToolResult(List.of(new TextContent("Error running ArchUnit architecture analysis: " + e.getMessage())), true);
        }
    }

    private static class ToolHandler {
        final String name;
        final String description;
        final Map<String, Object> inputSchema;
        final BiFunction<Object, Map<String, Object>, ToolResult> handler;

        ToolHandler(String name, String description, Map<String, Object> inputSchema, BiFunction<Object, Map<String, Object>, ToolResult> handler) {
            this.name = name;
            this.description = description;
            this.inputSchema = inputSchema;
            this.handler = handler;
        }
    }

    public static void main(String[] args) throws IOException {
        new ManualMcpServer().start();
    }
}