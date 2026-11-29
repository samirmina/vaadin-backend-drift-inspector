package com.backendmcp.mcp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class QualityAnalyzerConsolidatedConfigTargetedTest {
    @TempDir Path tempDir;
    private final ObjectMapper mapper = new ObjectMapper();

    private Path project() throws Exception {
        Path p = tempDir.resolve("p");
        Files.createDirectories(p.resolve("src/main/java/com/example"));
        Files.writeString(p.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>a</artifactId><version>1</version><properties><maven.compiler.source>17</maven.compiler.source><maven.compiler.target>17</maven.compiler.target></properties></project>");
        Files.writeString(p.resolve("src/main/java/com/example/App.java"), "package com.example; import org.springframework.stereotype.Component; @Component public class App { public String hi(){ return \"hi\"; } }");
        Path jacoco = p.resolve("target/site/jacoco");
        Files.createDirectories(jacoco);
        Files.writeString(jacoco.resolve("jacoco.xml"), "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><package name=\"com/example\"><class name=\"com/example/App\" sourcefilename=\"App.java\"><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></class><sourcefile name=\"App.java\"><line nr=\"1\" mi=\"0\" ci=\"5\" mb=\"0\" cb=\"0\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></sourcefile><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></package><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>");
        return p;
    }

    @Test
    void analyzeQualityAllChecksJsonHasModulesAndChecks() throws Exception {
        Path p = project();
        QualityAnalyzerConsolidatedConfig cfg = new QualityAnalyzerConsolidatedConfig();
        String out = cfg.analyzeQuality().call(mapper.writeValueAsString(Map.of(
                "backendRoot", p.toString(),
                "checks", List.of("all"),
                "outputFormat", "json",
                "multi_module", false)));
        JsonNode root = mapper.readTree(out);
        assertTrue(root.isObject(), out);
        assertTrue(root.size() >= 1);
        JsonNode module = root.fields().next().getValue();
        assertTrue(module.isArray());
        assertTrue(module.size() >= 20, "expected many checks, got " + module.size());
        boolean sawConfig = false; boolean sawLogging = false;
        for (JsonNode c : module) {
            assertTrue(c.has("check"));
            assertTrue(c.has("result"));
            String check = c.get("check").asText();
            String result = c.get("result").asText();
            if ("config_properties".equals(check)) sawConfig = true;
            if ("logging".equals(check)) sawLogging = true;
            assertFalse(result.isBlank(), check + " blank");
            assertNotEquals("null", result, check + " returned literal null");
            assertFalse(result.contains("ERROR running "), check + " should not fail: " + result);
            assertFalse(result.contains("ERROR: Unknown check"), check + " should not be unknown: " + result);
            assertTrue(result.length() > 5, check + " result too short: " + result);
        }
        assertTrue(sawConfig); assertTrue(sawLogging);
    }

    @Test
    void analyzeQualityUnknownAndSummaryFormatting() throws Exception {
        Path p = project();
        QualityAnalyzerConsolidatedConfig cfg = new QualityAnalyzerConsolidatedConfig();
        String out = cfg.analyzeQuality().call(mapper.writeValueAsString(Map.of(
                "backendRoot", p.toString(),
                "checks", List.of("nope_check", "config_properties"),
                "outputFormat", "summary",
                "multi_module", false)));
        assertTrue(out.contains("=== Module:"));
        assertTrue(out.contains("NOPE CHECK"));
        assertTrue(out.toUpperCase().contains("CONFIG PROPERTIES"));
        assertTrue(out.contains("Unknown check") || out.contains("ERROR: Unknown check"));
    }
}
