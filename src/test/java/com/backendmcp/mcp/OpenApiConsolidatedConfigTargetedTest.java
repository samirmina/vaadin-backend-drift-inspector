package com.backendmcp.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class OpenApiConsolidatedConfigTargetedTest {
    @TempDir Path tempDir;
    private final ObjectMapper mapper = new ObjectMapper();

    private Path project() throws Exception {
        Path p = tempDir.resolve("p");
        Files.createDirectories(p.resolve("src/main/java/com/example"));
        Files.writeString(p.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>a</artifactId><version>1</version><properties><maven.compiler.source>17</maven.compiler.source><maven.compiler.target>17</maven.compiler.target></properties></project>");
        Files.writeString(p.resolve("src/main/java/com/example/App.java"), "package com.example; public class App{} ");
        Path jacoco = p.resolve("target/site/jacoco");
        Files.createDirectories(jacoco);
        Files.writeString(jacoco.resolve("jacoco.xml"), "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><package name=\"com/example\"><class name=\"com/example/App\" sourcefilename=\"App.java\"><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></class><sourcefile name=\"App.java\"><line nr=\"1\" mi=\"0\" ci=\"5\" mb=\"0\" cb=\"0\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></sourcefile><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></package><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>");
        return p;
    }

    @Test
    void summaryAndJsonModes() throws Exception {
        Path p = project();
        OpenApiConsolidatedConfig cfg = new OpenApiConsolidatedConfig();
        String summary = cfg.analyzeOpenApi().call(mapper.writeValueAsString(Map.of("backendRoot", p.toString(), "outputFormat", "summary")));
        assertTrue(summary.contains("OpenAPI Analysis Report") || summary.contains("OpenAPI"));
        String json = cfg.analyzeOpenApi().call(mapper.writeValueAsString(Map.of("backendRoot", p.toString(), "outputFormat", "json")));
        assertNotNull(json);
        assertTrue(json.contains("{") || json.contains("openApiVersion") || json.toLowerCase().contains("version"));
    }

    @Test
    void driftWithVaadinRootAndCheckDrift() throws Exception {
        Path p = project();
        Path v = tempDir.resolve("v");
        Files.createDirectories(v.resolve("src/main/java/com/example"));
        Files.writeString(v.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>v</artifactId><version>1</version></project>");
        Files.writeString(v.resolve("src/main/java/com/example/V.java"), "package com.example; public class V{}");
        OpenApiConsolidatedConfig cfg = new OpenApiConsolidatedConfig();
        String out = cfg.analyzeOpenApi().call(mapper.writeValueAsString(Map.of(
                "backendRoot", p.toString(), "outputFormat", "drift", "checkDrift", true, "vaadinRoot", v.toString())));
        assertTrue(out.contains("=== OpenAPI Drift Analysis Report ==="));
        assertTrue(out.contains("Total drifts:"));
        assertTrue(out.contains("Critical:"));
        assertTrue(out.contains("=== Validation ==="));
        assertTrue(out.contains("Valid:"));
        assertTrue(out.contains("Errors:"));
        assertTrue(out.contains("Warnings:"));
    }

    @Test
    void driftRequiresVaadinRoot() throws Exception {
        Path p = project();
        OpenApiConsolidatedConfig cfg = new OpenApiConsolidatedConfig();
        String out = cfg.analyzeOpenApi().call(mapper.writeValueAsString(Map.of("backendRoot", p.toString(), "outputFormat", "drift", "checkDrift", true)));
        assertTrue(out.contains("vaadinRoot required") || out.toLowerCase().contains("error"));
        assertFalse(out.contains("=== Validation ==="), out);
    }

    @Test
    void checkDriftFalseNoValidationBlock() throws Exception {
        Path p = project();
        OpenApiConsolidatedConfig cfg = new OpenApiConsolidatedConfig();
        String out = cfg.analyzeOpenApi().call(mapper.writeValueAsString(Map.of("backendRoot", p.toString(), "outputFormat", "summary", "checkDrift", false)));
        assertFalse(out.contains("=== Validation ==="), out);
    }

    @Test
    void checkDriftWithoutVaadinRootReportsDriftRequirement() throws Exception {
        Path p = project();
        OpenApiConsolidatedConfig cfg = new OpenApiConsolidatedConfig();
        String out = cfg.analyzeOpenApi().call(mapper.writeValueAsString(Map.of(
                "backendRoot", p.toString(),
                "outputFormat", "summary",
                "checkDrift", true)));
        assertTrue(out.contains("vaadinRoot required for drift analysis"), out);
        assertFalse(out.contains("=== Validation ==="), out);
    }

    @Test
    void checkDriftWithVaadinRootAndSummaryFormatRunsDriftAndValidation() throws Exception {
        Path p = project();
        Path v = tempDir.resolve("v2");
        Files.createDirectories(v.resolve("src/main/java/com/example"));
        Files.writeString(v.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>v</artifactId><version>1</version></project>");
        Files.writeString(v.resolve("src/main/java/com/example/V.java"), "package com.example; public class V{}");
        OpenApiConsolidatedConfig cfg = new OpenApiConsolidatedConfig();
        String out = cfg.analyzeOpenApi().call(mapper.writeValueAsString(Map.of(
                "backendRoot", p.toString(),
                "outputFormat", "summary",
                "checkDrift", true,
                "vaadinRoot", v.toString())));
        assertTrue(out.contains("OpenAPI Drift Analysis Report"), out);
        assertTrue(out.contains("=== Validation ==="), out);
        assertFalse(out.contains("OpenAPI Analysis Report"), out);
    }
}
