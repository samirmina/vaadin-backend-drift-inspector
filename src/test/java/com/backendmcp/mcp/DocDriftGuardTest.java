package com.backendmcp.mcp;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class DocDriftGuardTest {

    private static final Set<String> OVERLAP_TOOLS = Set.of(
            "analyze_actuator_exposure",
            "analyze_api_versioning",
            "analyze_backward_compat",
            "analyze_code_quality",
            "analyze_interceptors_filters",
            "analyze_openapi",
            "analyze_swagger_exposure",
            "generate_openapi",
            "scan_dependency_vulnerabilities",
            "scan_license_compliance",
            "security_deep_scan",
            "security_scan",
            "test_vaadin_ui"
    );
    private static final int TOTAL_TOOL_REGISTRATIONS = 94;
    private static final int DEFAULT_TOOL_REGISTRATIONS = TOTAL_TOOL_REGISTRATIONS - OVERLAP_TOOLS.size();

    private static Path root() {
        Path p = Path.of("").toAbsolutePath();
        while (p != null && !Files.exists(p.resolve("pom.xml"))) p = p.getParent();
        return p == null ? Path.of("").toAbsolutePath() : p;
    }

    private static String read(String rel) throws IOException {
        return Files.readString(root().resolve(rel));
    }

    @Test
    void protocolVersionMatchesHandler() throws IOException {
        String handler = read("src/main/java/com/backendmcp/mcp/McpRequestHandler.java");
        assertTrue(handler.contains("return \"2024-11-05\";"), "Handler protocol version changed; update docs/tests");
        assertTrue(read("docs/mcp-contract.md").contains("2024-11-05"));
        assertTrue(read("README.md").contains("2024-11-05"));
    }

    @Test
    void toolCountMatchesRegisteredTools() throws IOException {
        long count;
        try (Stream<Path> walk = Files.walk(root().resolve("src/main/java/com/backendmcp/mcp"))) {
            count = walk.filter(p -> p.toString().endsWith(".java"))
                    .map(p -> { try { return Files.readString(p); } catch (IOException e) { return ""; } })
                    .mapToLong(s -> Pattern.compile("McpToolsConfig\\.tool\\(\\s*\\\"").matcher(s).results().count())
                    .sum();
        }
        assertEquals(TOTAL_TOOL_REGISTRATIONS, count, "Tool registration count changed; update README/docs/drift guard intentionally");
        assertEquals(13, OVERLAP_TOOLS.size(), "Overlap tool set size changed; update docs/drift guard intentionally");
        assertEquals(81, DEFAULT_TOOL_REGISTRATIONS, "Default tool count changed; update docs/drift guard intentionally");

        String readme = read("README.md");
        assertTrue(readme.contains("94"), "README should mention total tool registrations");
        assertTrue(readme.contains("81"), "README should mention default tool count with overlap disabled");
        assertTrue(readme.contains("mcp.tools.overlap.enabled"), "README should document overlap isolation flag");
        String contract = read("docs/mcp-contract.md");
        assertTrue(contract.contains("mcp.tools.overlap.enabled"), "MCP contract should document overlap isolation flag");
    }

    @Test
    void overlapIsolationIsDefaultOffAndDocumented() throws IOException {
        String props = read("src/main/resources/application.properties");
        assertTrue(props.contains("mcp.tools.overlap.enabled=false"), "Overlap tools must be disabled by default");
        for (String f : List.of(
                "src/main/java/com/backendmcp/mcp/SecurityToolsConfig.java",
                "src/main/java/com/backendmcp/mcp/Tier3Batch1ToolsConfig.java",
                "src/main/java/com/backendmcp/mcp/Tier2Batch5ToolsConfig.java",
                "src/main/java/com/backendmcp/mcp/OpenApiConsolidatedConfig.java")) {
            String src = read(f);
            assertTrue(src.contains("@ConditionalOnProperty(prefix = \"mcp.tools.overlap\""), "Missing overlap gate on " + f);
        }
        String generator = read("src/main/java/com/backendmcp/mcp/GeneratorToolsConfig.java");
        assertTrue(generator.contains("@ConditionalOnProperty(prefix = \"mcp.tools.overlap\""), "Missing overlap gate on generate_openapi");
        String infra = read("src/main/java/com/backendmcp/mcp/InfrastructureConsolidatedConfig.java");
        assertTrue(infra.contains("@ConditionalOnProperty(prefix = \"mcp.tools.overlap\""), "Missing overlap gate on test_vaadin_ui");
    }

    @Test
    void documentedProfilesAndContractsExist() throws IOException {
        for (String f : List.of(
                "src/main/resources/application.properties",
                "src/main/resources/application-default.properties",
                "src/main/resources/application-local.properties",
                "src/main/resources/application-production.properties",
                "docs/mcp-contract.md",
                "docs/security-operations.md",
                "docs/pit-comparable-evidence.md",
                "README.md",
                ".gitleaks.toml",
                ".github/workflows/ci.yml")) {
            assertTrue(Files.exists(root().resolve(f)), "Missing documented file: " + f);
        }
        String prod = read("src/main/resources/application-production.properties");
        assertTrue(prod.contains("MCP_AUTH_ENABLED"));
        assertTrue(prod.contains("MCP_AUTH_BEARER_TOKEN"));
        String contract = read("docs/mcp-contract.md");
        assertTrue(contract.contains("schemaVersion"), "MCP contract must document schema v2");
        assertTrue(contract.contains("minSeverity") && contract.contains("minConfidence"), "MCP contract must document precision controls");
    }

    @Test
    void stdioProtocolStdoutPreserved() throws IOException {
        String stdio = read("src/main/java/com/backendmcp/mcp/StdioMcpServer.java");
        assertTrue(stdio.contains("System.out.println(response);"), "MCP stdio stdout protocol write must remain");
    }
}
