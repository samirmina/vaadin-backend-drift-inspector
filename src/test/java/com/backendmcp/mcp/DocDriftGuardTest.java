package com.backendmcp.mcp;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DocDriftGuardTest {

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
        try (var walk = Files.walk(root().resolve("src/main/java/com/backendmcp/mcp"))) {
            count = walk.filter(p -> p.toString().endsWith(".java"))
                    .map(p -> { try { return Files.readString(p); } catch (IOException e) { return ""; } })
                    .mapToLong(s -> java.util.regex.Pattern.compile("McpToolsConfig\\.tool\\(\\s*\\\"").matcher(s).results().count())
                    .sum();
        }
        assertEquals(94, count, "Tool registration count changed; update README and drift guard intentionally");
        assertTrue(read("README.md").contains("94"), "README should mention current tool count");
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
    }

    @Test
    void stdioProtocolStdoutPreserved() throws IOException {
        String stdio = read("src/main/java/com/backendmcp/mcp/StdioMcpServer.java");
        assertTrue(stdio.contains("System.out.println(response);"), "MCP stdio stdout protocol write must remain");
    }
}
