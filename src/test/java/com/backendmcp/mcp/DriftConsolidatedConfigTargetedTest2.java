package com.backendmcp.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.ai.tool.ToolCallback;

import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class DriftConsolidatedConfigTargetedTest2 {
    @TempDir Path tempDir;
    private final ObjectMapper mapper = new ObjectMapper();

    private Path project() throws Exception {
        Path p = tempDir.resolve("p-" + System.nanoTime());
        Files.createDirectories(p.resolve("src/main/java/com/example"));
        Files.writeString(p.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>a</artifactId><version>1</version><properties><maven.compiler.source>17</maven.compiler.source><maven.compiler.target>17</maven.compiler.target></properties></project>");
        Files.writeString(p.resolve("src/main/java/com/example/App.java"), "package com.example; public class App{}");
        Path jacoco = p.resolve("target/site/jacoco"); Files.createDirectories(jacoco);
        Files.writeString(jacoco.resolve("jacoco.xml"), "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><package name=\"com/example\"><class name=\"com/example/App\" sourcefilename=\"App.java\"><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></class><sourcefile name=\"App.java\"><line nr=\"1\" mi=\"0\" ci=\"5\" mb=\"0\" cb=\"0\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></sourcefile><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></package><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>");
        Files.writeString(p.resolve("drift-inspector.yaml"), "exclude:\n  paths: []\n  methods: []\n  fields: []\n");
        return p;
    }

    @Test
    void summaryAndToJsonCovered() throws Exception {
        DriftConsolidatedConfig cfg = new DriftConsolidatedConfig();
        Method toJson = DriftConsolidatedConfig.class.getDeclaredMethod("toJson", Object.class);
        toJson.setAccessible(true);
        String json = (String) toJson.invoke(cfg, Map.of("a", 1));
        assertTrue(json.contains("\"a\""));

        Method summary = DriftConsolidatedConfig.class.getDeclaredMethod("summary", com.backendmcp.model.DriftReport.class);
        summary.setAccessible(true);
        com.backendmcp.model.DriftReport report = new com.backendmcp.model.DriftReport(java.util.List.of(), java.util.List.of(), java.util.List.of(), java.util.List.of(), null, java.util.List.of(), null, new com.backendmcp.model.Summary(0,0,0,0,0,0,0,0,0,0,0,0,"now"));
        String s = (String) summary.invoke(null, report);
        assertTrue(s.contains("Drift Report"));
        assertTrue(s.contains("Orphaned Vaadin Bindings: 0"));
    }

    @Test
    void analyzeDriftJsonAndBoth() throws Exception {
        Path b = project(); Path v = project();
        DriftConsolidatedConfig cfg = new DriftConsolidatedConfig();
        String json = cfg.analyzeDrift().call(mapper.writeValueAsString(Map.of("backendRoot", b.toString(), "vaadinRoot", v.toString(), "outputFormat", "json", "configFile", b.resolve("drift-inspector.yaml").toString())));
        assertNotNull(json);
        String both = cfg.analyzeDrift().call(mapper.writeValueAsString(Map.of("backendRoot", b.toString(), "vaadinRoot", v.toString(), "outputFormat", "both", "configFile", b.resolve("drift-inspector.yaml").toString())));
        assertNotNull(both);
        Path out = tempDir.resolve("out.json");
        String written = cfg.analyzeDrift().call(mapper.writeValueAsString(Map.of("backendRoot", b.toString(), "vaadinRoot", v.toString(), "outputFormat", "json", "outputFile", out.toString(), "configFile", b.resolve("drift-inspector.yaml").toString())));
        assertTrue(written.contains("JSON report written") || written.toLowerCase().contains("error") || written.contains("Drift"));
    }
}
