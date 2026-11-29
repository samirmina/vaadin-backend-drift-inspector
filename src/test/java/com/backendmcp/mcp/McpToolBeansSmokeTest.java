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

class McpToolBeansSmokeTest {
    @TempDir Path tempDir;
    private final ObjectMapper mapper = new ObjectMapper();

    private Path projectWithCoverage() throws Exception {
        Path p = tempDir.resolve("proj-" + System.nanoTime());
        Files.createDirectories(p.resolve("src/main/java/com/example"));
        Files.writeString(p.resolve("pom.xml"),
                "<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>a</artifactId><version>1</version>" +
                "<properties><maven.compiler.source>17</maven.compiler.source><maven.compiler.target>17</maven.compiler.target></properties></project>");
        Files.writeString(p.resolve("src/main/java/com/example/App.java"),
                "package com.example; public class App { public String hi(){return \"hi\";} public void n(){}} ");
        Path jacoco = p.resolve("target/site/jacoco");
        Files.createDirectories(jacoco);
        Files.writeString(jacoco.resolve("jacoco.xml"),
                "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\">" +
                "<report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/>" +
                "<package name=\"com/example\"><class name=\"com/example/App\" sourcefilename=\"App.java\">" +
                "<method name=\"hi\" desc=\"()Ljava/lang/String;\" line=\"1\"><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"1\"/><counter type=\"LINE\" missed=\"0\" covered=\"1\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"1\"/><counter type=\"METHOD\" missed=\"0\" covered=\"1\"/></method>" +
                "<counter type=\"INSTRUCTION\" missed=\"0\" covered=\"1\"/><counter type=\"LINE\" missed=\"0\" covered=\"1\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"1\"/><counter type=\"METHOD\" missed=\"0\" covered=\"1\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></class>" +
                "<sourcefile name=\"App.java\"><line nr=\"1\" mi=\"0\" ci=\"1\" mb=\"0\" cb=\"0\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"1\"/><counter type=\"LINE\" missed=\"0\" covered=\"1\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"1\"/><counter type=\"METHOD\" missed=\"0\" covered=\"1\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></sourcefile>" +
                "<counter type=\"INSTRUCTION\" missed=\"0\" covered=\"1\"/><counter type=\"LINE\" missed=\"0\" covered=\"1\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"1\"/><counter type=\"METHOD\" missed=\"0\" covered=\"1\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></package>" +
                "<counter type=\"INSTRUCTION\" missed=\"0\" covered=\"1\"/><counter type=\"LINE\" missed=\"0\" covered=\"1\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"1\"/><counter type=\"METHOD\" missed=\"0\" covered=\"1\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>");
        return p;
    }

    private String call(ToolCallback tool, Map<String, Object> args) throws Exception {
        String out = tool.call(mapper.writeValueAsString(args));
        assertNotNull(out);
        return out;
    }

    @Test
    void tier1Batch1Tools() throws Exception {
        Path p = projectWithCoverage();
        Tier1Batch1ToolsConfig cfg = new Tier1Batch1ToolsConfig();
        for (ToolCallback t : List.of(cfg.analyzeDbMigration(), cfg.analyzeExceptionHandling(), cfg.analyzeValidation(), cfg.analyzeCaching(), cfg.analyzeAsyncReactive())) {
            String out = call(t, Map.of("backendRoot", p.toString(), "projectRoot", p.toString()));
            assertFalse(out.isBlank());
        }
    }

    @Test
    void tier1Batch2Tools() throws Exception {
        Path p = projectWithCoverage();
        Tier1Batch2ToolsConfig cfg = new Tier1Batch2ToolsConfig();
        for (ToolCallback t : List.of(cfg.analyzeConfigProperties(), cfg.analyzeI18n(), cfg.analyzeRateLimiting(), cfg.analyzeLogging(), cfg.analyzeHealth())) {
            String out = call(t, Map.of("backendRoot", p.toString(), "projectRoot", p.toString()));
            assertFalse(out.isBlank());
        }
    }

    @Test
    void securityPipelinePerformanceTools() throws Exception {
        Path p = projectWithCoverage();
        SecurityToolsConfig sec = new SecurityToolsConfig();
        call(sec.securityScan(), Map.of("backendRoot", p.toString(), "projectRoot", p.toString()));
        call(sec.securityDeepScan(), Map.of("backendRoot", p.toString(), "projectRoot", p.toString()));

        PipelineToolsConfig pipe = new PipelineToolsConfig();
        call(pipe.analyzePipeline(), Map.of("backendRoot", p.toString(), "projectRoot", p.toString()));
        call(pipe.analyzeDependencies(), Map.of("backendRoot", p.toString(), "projectRoot", p.toString()));

        PerformanceToolsConfig perf = new PerformanceToolsConfig();
        call(perf.analyzePerformance(), Map.of("backendRoot", p.toString(), "projectRoot", p.toString()));
        call(perf.benchmarkAnalysis(), Map.of("backendRoot", p.toString(), "projectRoot", p.toString(), "iterations", 1));
    }

    @Test
    void generatorConsolidatedConfig() throws Exception {
        Path p = projectWithCoverage();
        Path vaadin = p.resolve("vaadin");
        Files.createDirectories(vaadin.resolve("src/main/java/com/example"));
        Files.writeString(vaadin.resolve("pom.xml"), Files.readString(p.resolve("pom.xml")));
        Path vJacoco = vaadin.resolve("target/site/jacoco");
        Files.createDirectories(vJacoco);
        Files.copy(p.resolve("target/site/jacoco/jacoco.xml"), vJacoco.resolve("jacoco.xml"));

        GeneratorConsolidatedConfig cfg = new GeneratorConsolidatedConfig();
        String out = call(cfg.generateArtifact(), Map.of("type", "entity", "vaadinRoot", vaadin.toString(), "projectRoot", vaadin.toString()));
        assertTrue(out.contains("modules") || out.contains("entity") || out.contains("error"));
        String bad = call(cfg.generateArtifact(), Map.of("type", "nope", "projectRoot", p.toString()));
        assertTrue(bad.contains("Unknown") || bad.contains("error"));
    }

    @Test
    void qualityAnalyzerSubset() throws Exception {
        Path p = projectWithCoverage();
        QualityAnalyzerConsolidatedConfig cfg = new QualityAnalyzerConsolidatedConfig();
        String out = call(cfg.analyzeQuality(), Map.of("backendRoot", p.toString(), "projectRoot", p.toString(), "checks", List.of("config_properties", "logging"), "outputFormat", "summary", "parallel", false));
        assertTrue(out.contains("Module") || out.contains("CONFIG") || out.contains("LOGGING") || out.contains("error"));
    }

    @Test
    void securityConsolidatedModes() throws Exception {
        Path p = projectWithCoverage();
        SecurityConsolidatedConfig cfg = new SecurityConsolidatedConfig();
        String intent = call(cfg.analyzeSecurity(), Map.of("backendRoot", p.toString(), "projectRoot", p.toString(), "mode", "intent", "outputFormat", "summary"));
        assertTrue(intent.contains("Security") || intent.contains("Module"));
        String deep = call(cfg.analyzeSecurity(), Map.of("backendRoot", p.toString(), "projectRoot", p.toString(), "mode", "deep", "outputFormat", "detailed"));
        assertTrue(deep.contains("Security") || deep.contains("Module"));
        String json = call(cfg.analyzeSecurity(), Map.of("backendRoot", p.toString(), "projectRoot", p.toString(), "mode", "both", "outputFormat", "json"));
        assertTrue(json.trim().startsWith("[") || json.contains("module"));
    }
}
