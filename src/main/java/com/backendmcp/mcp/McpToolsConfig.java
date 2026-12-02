package com.backendmcp.mcp;

import com.backendmcp.platform.TargetProject;
import com.backendmcp.verification.DeadCodeDetector;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.DefaultToolDefinition;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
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
 * <p>
 * Domain-specific tool beans are defined in separate {@link Configuration}
 * classes:
 * <ul>
 *   <li>{@link SecurityToolsConfig} — security_scan, security_deep_scan</li>
 *   <li>{@link PerformanceToolsConfig} — analyze_performance, benchmark_analysis</li>
 *   <li>{@link PipelineToolsConfig} — analyze_pipeline, analyze_dependencies</li>
 *   <li>{@link GeneratorToolsConfig} — generate_controller, generate_entity, generate_openapi</li>
 *   <li>{@link VaadinToolsConfig} — all Vaadin analysis tools</li>
 *   <li>{@link DriftConsolidatedConfig} — analyze_drift, verify_cross_tier,
 *       detect_dead_code</li>
 *   <li>{@link OpenApiConsolidatedConfig} — analyze_openapi, analyze_openapi_drift</li>
 *   <li>{@link DataFlowToolsConfig} — analyze_dataflow</li>
 *   <li>{@link ArchUnitToolsConfig} — all ArchUnit tools</li>
 *   <li>{@link InfrastructureConsolidatedConfig} — config, cache, trace,
 *       platform, build_and_test, test_vaadin_ui</li>
 * </ul>
 */
@Configuration
public class McpToolsConfig {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    /* ------------------------------------------------------------------ */
    /* Helper: build a ToolCallback from name, description, schema, logic */
    /* ------------------------------------------------------------------ */

    public static ToolCallback tool(String name, String description, String inputSchema,
                                     Function<Map<String, Object>, String> logic) {
        return tool(name, description, inputSchema, logic, null);
    }

    public static ToolCallback tool(String name, String description, String inputSchema,
                                     Function<Map<String, Object>, String> logic,
                                     Function<Map<String, Object>, String> gateCheck) {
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
                    if (gateCheck != null) {
                        String gateResult = gateCheck.apply(args);
                        if (gateResult != null) {
                            return gateResult;
                        }
                    }
                    return logic.apply(args);
                } catch (IllegalArgumentException e) {
                    logToolError(name, "INVALID_ARGUMENT", e);
                    return errorJson("INVALID_ARGUMENT", e.getMessage());
                } catch (Exception e) {
                    logToolError(name, "TOOL_EXECUTION_ERROR", e);
                    return errorJson("TOOL_EXECUTION_ERROR", safeMessage(e));
                }
            }
        };
    }

    public static String serialize(Object obj) {
        try {
            return MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(obj);
        } catch (Exception e) {
            return errorJson("SERIALIZATION_ERROR", safeMessage(e));
        }
    }

    public static String errorJson(String code, String message) {
        return serialize(Map.of("error", Map.of("code", code, "message", message == null ? "Unknown error" : message)));
    }

    private static String safeMessage(Exception e) {
        String msg = e.getMessage();
        if (msg == null || msg.isBlank()) return e.getClass().getSimpleName();
        return msg;
    }

    private static void logToolError(String tool, String code, Exception e) {
        org.slf4j.LoggerFactory.getLogger(McpToolsConfig.class).warn("[MCP] tool={} code={} error={}", tool, code, safeMessage(e));
    }


    public static com.backendmcp.config.DriftInspectorConfig loadMcpConfig(Map<String, Object> args) {
        try {
            String configFile = String.valueOf(args.getOrDefault("configFile", "drift-inspector.yaml"));
            return com.backendmcp.config.ConfigLoader.load(java.nio.file.Paths.get(configFile));
        } catch (Exception ignored) {
            return new com.backendmcp.config.DriftInspectorConfig();
        }
    }
    /* ------------------------------------------------------------------ */
    /* Helper: coverage gate enforcement                                  */
    /* ------------------------------------------------------------------ */

    /**
     * Enforces the hard 99.9% coverage gate before any analysis runs.
     * Returns an error JSON string if coverage is below threshold, or null if the gate passes.
     */
    public static String checkCoverageGate(Path projectRoot) {
        Path jacocoXml = projectRoot.resolve("target/site/jacoco/jacoco.xml");
        if (!Files.exists(jacocoXml)) {
            return errorJson("COVERAGE_GATE_FAILED", "No JaCoCo report found at " + jacocoXml
                + ". Run tests with JaCoCo enabled first, then re-run analysis.");
        }

        TargetProject project = TargetProject.discover(projectRoot)
                .orElseThrow(() -> new IllegalStateException("No recognized build system at: " + projectRoot));
        DeadCodeDetector detector = new DeadCodeDetector(project, jacocoXml);
        com.backendmcp.verification.DeadCodeReport report = detector.analyze();

        if (!report.isSufficientlyCovered()) {
            return errorJson("COVERAGE_GATE_FAILED", report.thresholdComparison());
        }

        return null;
    }

    /* ------------------------------------------------------------------ */
    /* Helper: resolve project root from tool args                        */
    /* ------------------------------------------------------------------ */

    /**
     * Resolves the project root directory from tool arguments.
     * Tries projectRoot, then backendRoot/vaadinRoot walking up to find pom.xml.
     */
    public static Path resolveProjectRoot(Map<String, Object> args) {
        if (args.containsKey("projectRoot")) {
            return Paths.get((String) args.get("projectRoot")).toAbsolutePath().normalize();
        }
        if (args.containsKey("backendRoot")) {
            return findProjectRoot(Paths.get((String) args.get("backendRoot")));
        }
        if (args.containsKey("vaadinRoot")) {
            return findProjectRoot(Paths.get((String) args.get("vaadinRoot")));
        }
        return null;
    }

    private static Path findProjectRoot(Path sourceRoot) {
        Path current = sourceRoot.toAbsolutePath().normalize();
        for (int i = 0; i < 12 && current != null; i++) {
            if (Files.exists(current.resolve("pom.xml"))) {
                return current;
            }
            Path parent = current.getParent();
            if (parent == null || parent.equals(current)) {
                break;
            }
            current = parent;
        }
        return sourceRoot.toAbsolutePath().normalize();
    }

    /**
     * Coverage gate check extracted from tool arguments.
     * Returns an error JSON string if coverage is below threshold, or null if gate passes.
     */
    public static String coverageGateFromArgs(Map<String, Object> args) {
        Path projectRoot = resolveProjectRoot(args);
        if (projectRoot == null) {
            return null;
        }
        return checkCoverageGate(projectRoot);
    }

    /* ------------------------------------------------------------------ */
    /* Schema fragments                                                   */
    /* ------------------------------------------------------------------ */

    public static final String BACKEND_VAADIN_SCHEMA = """
        {
          "type": "object",
          "properties": {
            "backendRoot": { "type": "string", "description": "Path to backend source root" },
            "vaadinRoot": { "type": "string", "description": "Path to Vaadin source root" },
            "configFile": { "type": "string", "description": "Optional config file path (default drift-inspector.yaml)" }
          },
          "required": ["backendRoot", "vaadinRoot"]
        }""";

    public static final String BACKEND_ONLY_SCHEMA = """
        {
          "type": "object",
          "properties": {
            "backendRoot": { "type": "string", "description": "Path to backend source root" },
            "configFile": { "type": "string", "description": "Optional config file path (default drift-inspector.yaml)" }
          },
          "required": ["backendRoot"]
        }""";

    public static final String VAADIN_ONLY_SCHEMA = """
        {
          "type": "object",
          "properties": {
            "vaadinRoot": { "type": "string", "description": "Path to Vaadin source root" },
            "configFile": { "type": "string", "description": "Optional config file path (default drift-inspector.yaml)" }
          },
          "required": ["vaadinRoot"]
        }""";

    public static final String PROJECT_SCHEMA = """
        {
          "type": "object",
          "properties": {
            "projectRoot": { "type": "string", "description": "Path to project root" }
          },
          "required": ["projectRoot"]
        }""";
}
