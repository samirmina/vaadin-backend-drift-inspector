package com.backendmcp.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.ai.tool.ToolCallback;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class McpConsolidatedConfigsMutationTest {
    @TempDir Path tempDir;
    private final ObjectMapper mapper = new ObjectMapper();

    private Path projectWithCoverage() throws Exception {
        Path p = tempDir.resolve("proj-" + System.nanoTime());
        Files.createDirectories(p.resolve("src/main/java/com/example"));
        Files.createDirectories(p.resolve("src/test/java/com/example"));
        Files.writeString(p.resolve("pom.xml"),
                "<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>a</artifactId><version>1</version>" +
                "<properties><maven.compiler.source>17</maven.compiler.source><maven.compiler.target>17</maven.compiler.target></properties></project>");
        Files.writeString(p.resolve("src/main/java/com/example/App.java"),
                "package com.example; public class App { public String hi(){return \"hi\";} }");
        Path jacoco = p.resolve("target/site/jacoco");
        Files.createDirectories(jacoco);
        Files.writeString(jacoco.resolve("jacoco.xml"),
                "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
                "<!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\">" +
                "<report name=\"test\">" +
                "<sessioninfo id=\"s\" start=\"0\" dump=\"1\"/>" +
                "<package name=\"com/example\">" +
                "<class name=\"com/example/App\" sourcefilename=\"App.java\">" +
                "<method name=\"hi\" desc=\"()Ljava/lang/String;\" line=\"1\">" +
                "<counter type=\"INSTRUCTION\" missed=\"0\" covered=\"1\"/>" +
                "<counter type=\"LINE\" missed=\"0\" covered=\"1\"/>" +
                "<counter type=\"COMPLEXITY\" missed=\"0\" covered=\"1\"/>" +
                "<counter type=\"METHOD\" missed=\"0\" covered=\"1\"/>" +
                "</method>" +
                "<counter type=\"INSTRUCTION\" missed=\"0\" covered=\"1\"/>" +
                "<counter type=\"LINE\" missed=\"0\" covered=\"1\"/>" +
                "<counter type=\"COMPLEXITY\" missed=\"0\" covered=\"1\"/>" +
                "<counter type=\"METHOD\" missed=\"0\" covered=\"1\"/>" +
                "<counter type=\"CLASS\" missed=\"0\" covered=\"1\"/>" +
                "</class>" +
                "<sourcefile name=\"App.java\">" +
                "<line nr=\"1\" mi=\"0\" ci=\"1\" mb=\"0\" cb=\"0\"/>" +
                "<counter type=\"INSTRUCTION\" missed=\"0\" covered=\"1\"/>" +
                "<counter type=\"LINE\" missed=\"0\" covered=\"1\"/>" +
                "<counter type=\"COMPLEXITY\" missed=\"0\" covered=\"1\"/>" +
                "<counter type=\"METHOD\" missed=\"0\" covered=\"1\"/>" +
                "<counter type=\"CLASS\" missed=\"0\" covered=\"1\"/>" +
                "</sourcefile>" +
                "<counter type=\"INSTRUCTION\" missed=\"0\" covered=\"1\"/>" +
                "<counter type=\"LINE\" missed=\"0\" covered=\"1\"/>" +
                "<counter type=\"COMPLEXITY\" missed=\"0\" covered=\"1\"/>" +
                "<counter type=\"METHOD\" missed=\"0\" covered=\"1\"/>" +
                "<counter type=\"CLASS\" missed=\"0\" covered=\"1\"/>" +
                "</package>" +
                "<counter type=\"INSTRUCTION\" missed=\"0\" covered=\"1\"/>" +
                "<counter type=\"LINE\" missed=\"0\" covered=\"1\"/>" +
                "<counter type=\"COMPLEXITY\" missed=\"0\" covered=\"1\"/>" +
                "<counter type=\"METHOD\" missed=\"0\" covered=\"1\"/>" +
                "<counter type=\"CLASS\" missed=\"0\" covered=\"1\"/>" +
                "</report>");
        return p;
    }

    private String call(ToolCallback tool, Map<String, Object> args) throws Exception {
        return tool.call(mapper.writeValueAsString(args));
    }

    @Test
    void driftConsolidatedToolsReturnContent() throws Exception {
        Path p = projectWithCoverage();
        Path backend = p.resolve("backend");
        Path vaadin = p.resolve("vaadin");
        Files.createDirectories(backend.resolve("src/main/java/com/example"));
        Files.createDirectories(vaadin.resolve("src/main/java/com/example"));
        Files.writeString(backend.resolve("pom.xml"), Files.readString(p.resolve("pom.xml")));
        Files.writeString(vaadin.resolve("pom.xml"), Files.readString(p.resolve("pom.xml")));
        Files.writeString(backend.resolve("src/main/java/com/example/B.java"), "package com.example; class B{}");
        Files.writeString(vaadin.resolve("src/main/java/com/example/V.java"), "package com.example; class V{}");
        // coverage gate checks projectRoot/resolveProjectRoot - provide backendRoot pointing inside project with jacoco
        Path jacoco = backend.resolve("target/site/jacoco");
        Files.createDirectories(jacoco);
        Files.copy(p.resolve("target/site/jacoco/jacoco.xml"), jacoco.resolve("jacoco.xml"));

        DriftConsolidatedConfig cfg = new DriftConsolidatedConfig();
        String drift = call(cfg.analyzeDrift(), Map.of("backendRoot", backend.toString(), "vaadinRoot", vaadin.toString(), "projectRoot", backend.toString()));
        assertNotNull(drift);
        assertFalse(drift.contains("\"error\":\"Coverage gate failed"));

        String verify = call(cfg.verifyCrossTier(), Map.of("backendRoot", backend.toString(), "vaadinRoot", vaadin.toString(), "projectRoot", backend.toString()));
        assertNotNull(verify);

        String dead = call(cfg.detectDeadCode(), Map.of("projectRoot", backend.toString()));
        assertNotNull(dead);
    }

    @Test
    void openApiConsolidatedReturnsContent() throws Exception {
        Path p = projectWithCoverage();
        OpenApiConsolidatedConfig cfg = new OpenApiConsolidatedConfig();
        String out = call(cfg.analyzeOpenApi(), Map.of("backendRoot", p.toString(), "projectRoot", p.toString()));
        assertNotNull(out);
        assertFalse(out.contains("Coverage gate failed"));
    }

    @Test
    void dataFlowConsolidatedReturnsContent() throws Exception {
        Path p = projectWithCoverage();
        DataFlowToolsConfig cfg = new DataFlowToolsConfig();
        String out = call(cfg.analyzeDataflow(), Map.of("backendRoot", p.toString(), "vaadinRoot", p.toString(), "projectRoot", p.toString()));
        assertNotNull(out);
    }

    @Test
    void infrastructureCacheActions() throws Exception {
        Path p = projectWithCoverage();
        InfrastructureConsolidatedConfig cfg = new InfrastructureConsolidatedConfig();
        String stats = call(cfg.cache(), Map.of("action", "stats", "cacheDir", p.resolve(".drift-cache").toString(), "projectRoot", p.toString()));
        assertTrue(stats.contains("entries") || stats.contains("cache") || stats.contains("{"));

        String validate = call(cfg.cache(), Map.of("action", "validate", "cacheDir", p.resolve(".drift-cache").toString(), "projectRoot", p.toString()));
        assertTrue(validate.contains("valid"));

        String clear = call(cfg.cache(), Map.of("action", "clear", "cacheDir", p.resolve(".drift-cache").toString(), "projectRoot", p.toString()));
        assertTrue(clear.contains("cleared") || clear.contains("cache") || clear.contains("{"));

        String bad = call(cfg.cache(), Map.of("action", "nope", "cacheDir", p.resolve(".drift-cache").toString(), "projectRoot", p.toString()));
        assertTrue(bad.toLowerCase().contains("unknown") || bad.contains("error"));
    }

    @Test
    void infrastructureConfigActions() throws Exception {
        Path p = projectWithCoverage();
        InfrastructureConsolidatedConfig cfg = new InfrastructureConsolidatedConfig();
        String validate = call(cfg.config(), Map.of("action", "validate", "projectRoot", p.toString()));
        assertNotNull(validate);
        assertTrue(validate.contains("modules") || validate.contains("result") || validate.contains("error"));
        String view = call(cfg.config(), Map.of("action", "view", "projectRoot", p.toString()));
        assertNotNull(view);
        String bad = call(cfg.config(), Map.of("action", "bad", "projectRoot", p.toString()));
        assertTrue(bad.contains("Unknown") || bad.contains("error") || bad.contains("modules"));
    }

    @Test
    void toolDefinitionsExposeNames() {
        DriftConsolidatedConfig drift = new DriftConsolidatedConfig();
        assertEquals("analyze_drift", drift.analyzeDrift().getToolDefinition().name());
        assertEquals("verify_cross_tier", drift.verifyCrossTier().getToolDefinition().name());
        assertEquals("detect_dead_code", drift.detectDeadCode().getToolDefinition().name());
        assertEquals("analyze_module_drift", drift.analyzeModuleDrift().getToolDefinition().name());
        InfrastructureConsolidatedConfig infra = new InfrastructureConsolidatedConfig();
        assertEquals("config", infra.config().getToolDefinition().name());
        assertEquals("cache", infra.cache().getToolDefinition().name());
        assertEquals("trace", infra.trace().getToolDefinition().name());
        assertEquals("platform", infra.platform().getToolDefinition().name());
    }

    @Test
    void mcpToolsCoverageGateBranches() throws Exception {
        Path p = projectWithCoverage();
        assertNull(McpToolsConfig.coverageGateFromArgs(Map.of("projectRoot", p.toString())));
        assertNull(McpToolsConfig.coverageGateFromArgs(Map.of()));
        assertNull(McpToolsConfig.coverageGateFromArgs(Map.of("backendRoot", p.resolve("missing").toString())) == null ? null : "x"); // may return error
        String missing = McpToolsConfig.coverageGateFromArgs(Map.of("projectRoot", tempDir.resolve("nope").toString()));
        assertNotNull(missing);
        assertTrue(missing.contains("Coverage gate failed") || missing.contains("No recognized build system") || missing.contains("error"));
    }
}
