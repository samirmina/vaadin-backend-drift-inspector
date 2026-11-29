package com.backendmcp.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.ai.tool.ToolCallback;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class DriftConsolidatedConfigTargetedTest {
    @TempDir Path tempDir;
    private final ObjectMapper mapper = new ObjectMapper();

    private Path module(String name) throws Exception {
        Path p = tempDir.resolve(name);
        Files.createDirectories(p.resolve("src/main/java/com/example"));
        Files.writeString(p.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>"+name+"</artifactId><version>1.0.0</version><properties><maven.compiler.source>17</maven.compiler.source><maven.compiler.target>17</maven.compiler.target></properties></project>");
        Files.writeString(p.resolve("src/main/java/com/example/App.java"), "package com.example; public class App { public String hi(){return \"hi\";} }");
        Path jacoco = p.resolve("target/site/jacoco");
        Files.createDirectories(jacoco);
        Files.writeString(jacoco.resolve("jacoco.xml"), "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><package name=\"com/example\"><class name=\"com/example/App\" sourcefilename=\"App.java\"><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></class><sourcefile name=\"App.java\"><line nr=\"1\" mi=\"0\" ci=\"5\" mb=\"0\" cb=\"0\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></sourcefile><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></package><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>");
        return p;
    }

    private Path multiModule() throws Exception {
        Path root = tempDir.resolve("root-" + System.nanoTime());
        Files.createDirectories(root);
        Files.writeString(root.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>root</artifactId><version>1</version><packaging>pom</packaging><modules><module>backend</module><module>ui</module></modules></project>");
        Path backend = root.resolve("backend");
        Path ui = root.resolve("ui");
        Files.createDirectories(backend.resolve("src/main/java/com/example"));
        Files.createDirectories(ui.resolve("src/main/java/com/example"));
        Files.writeString(backend.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><parent><groupId>g</groupId><artifactId>root</artifactId><version>1</version></parent><artifactId>backend</artifactId><properties><maven.compiler.source>17</maven.compiler.source><maven.compiler.target>17</maven.compiler.target></properties></project>");
        Files.writeString(ui.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><parent><groupId>g</groupId><artifactId>root</artifactId><version>1</version></parent><artifactId>ui</artifactId><properties><maven.compiler.source>17</maven.compiler.source><maven.compiler.target>17</maven.compiler.target></properties></project>");
        Files.writeString(backend.resolve("src/main/java/com/example/B.java"), "package com.example; public class B{}");
        Files.writeString(ui.resolve("src/main/java/com/example/U.java"), "package com.example; public class U{}");
        for (Path m : new Path[]{backend, ui}) {
            Path jacoco = m.resolve("target/site/jacoco"); Files.createDirectories(jacoco);
            Files.writeString(jacoco.resolve("jacoco.xml"), "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><package name=\"com/example\"><class name=\"com/example/App\" sourcefilename=\"App.java\"><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></class><sourcefile name=\"App.java\"><line nr=\"1\" mi=\"0\" ci=\"5\" mb=\"0\" cb=\"0\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></sourcefile><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></package><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>");
        }
        Files.writeString(root.resolve("drift-inspector.yaml"), "exclude:\n  paths: []\n  methods: []\n  fields: []\n");
        Path rootJacoco = root.resolve("target/site/jacoco");
        Files.createDirectories(rootJacoco);
        Files.writeString(rootJacoco.resolve("jacoco.xml"), "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><package name=\"com/example\"><class name=\"com/example/App\" sourcefilename=\"App.java\"><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></class><sourcefile name=\"App.java\"><line nr=\"1\" mi=\"0\" ci=\"5\" mb=\"0\" cb=\"0\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></sourcefile><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></package><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>");
        return root;
    }

    private String call(ToolCallback cb, Map<String,Object> args) throws Exception {
        return cb.call(mapper.writeValueAsString(args));
    }

    @Test
    void moduleDriftAndCrossTierPaths() throws Exception {
        Path root = multiModule();
        DriftConsolidatedConfig cfg = new DriftConsolidatedConfig();

        String missing = call(cfg.analyzeModuleDrift(), Map.of("projectRoot", tempDir.resolve("nope").toString(), "backendModule","backend","vaadinModule","ui"));
        assertTrue(missing.contains("error"));

        String badBackend = call(cfg.analyzeModuleDrift(), Map.of("projectRoot", root.toString(), "backendModule","nope","vaadinModule","ui"));
        assertTrue(badBackend.contains("error") || badBackend.toLowerCase().contains("not found"));
        String badVaadin = call(cfg.analyzeModuleDrift(), Map.of("projectRoot", root.toString(), "backendModule","backend","vaadinModule","nope"));
        assertTrue(badVaadin.contains("error") || badVaadin.toLowerCase().contains("not found"));

        String ok = call(cfg.analyzeModuleDrift(), Map.of("projectRoot", root.toString(), "backendModule","backend","vaadinModule","ui", "outputFormat","summary", "configFile", root.resolve("drift-inspector.yaml").toString()));
        assertTrue(ok.contains("Module-Level Drift Report"));
        assertTrue(ok.contains("Backend Module: backend"));
        assertTrue(ok.contains("Vaadin Module: ui"));
        assertFalse(ok.contains("=== JSON Report ==="));

        String jsonOut = call(cfg.analyzeModuleDrift(), Map.of("projectRoot", root.toString(), "backendModule","backend","vaadinModule","ui", "outputFormat","json", "configFile", root.resolve("drift-inspector.yaml").toString()));
        assertNotNull(jsonOut);
        assertFalse(jsonOut.isBlank());
        assertTrue(jsonOut.contains("=== JSON Report ===") || jsonOut.contains("Module-Level Drift Report"));
        assertTrue(jsonOut.contains("=== JSON Report ==="));
        assertFalse(jsonOut.contains("=== Drift Report ==="));

        Path outFile = tempDir.resolve("drift-module-report.json");
        String both = call(cfg.analyzeModuleDrift(), Map.of("projectRoot", root.toString(), "backendModule","backend","vaadinModule","ui", "outputFormat","both", "outputFile", outFile.toString(), "configFile", root.resolve("drift-inspector.yaml").toString()));
        assertTrue(both.contains("JSON report written to:"));
        assertTrue(Files.exists(outFile));
        assertTrue(Files.size(outFile) > 0);

        String ctMissing = call(cfg.verifyModuleCrossTier(), Map.of("projectRoot", tempDir.resolve("nope").toString(), "backendModule","backend","vaadinModule","ui"));
        assertTrue(ctMissing.contains("\"error\""));
        String ctBadB = call(cfg.verifyModuleCrossTier(), Map.of("projectRoot", root.toString(), "backendModule","nope","vaadinModule","ui"));
        assertTrue(ctBadB.contains("\"error\"") || ctBadB.toLowerCase().contains("not found"));
        String ctBadV = call(cfg.verifyModuleCrossTier(), Map.of("projectRoot", root.toString(), "backendModule","backend","vaadinModule","nope"));
        assertTrue(ctBadV.contains("\"error\"") || ctBadV.toLowerCase().contains("not found"));
        String ctOk = call(cfg.verifyModuleCrossTier(), Map.of("projectRoot", root.toString(), "backendModule","backend","vaadinModule","ui", "configFile", root.resolve("drift-inspector.yaml").toString()));
        assertNotNull(ctOk);
        assertFalse(ctOk.isBlank());
    }

    @Test
    void detectDeadCodeCustomPathAndSummary() throws Exception {
        Path p = module("p");
        DriftConsolidatedConfig cfg = new DriftConsolidatedConfig();
        String custom = call(cfg.detectDeadCode(), Map.of("projectRoot", p.toString(), "jacocoReportPath", p.resolve("target/site/jacoco/jacoco.xml").toString()));
        assertNotNull(custom);
        assertFalse(custom.isBlank());
        String def = call(cfg.detectDeadCode(), Map.of("projectRoot", p.toString()));
        assertNotNull(def);
        assertFalse(def.isBlank());

        String missing = call(cfg.detectDeadCode(), Map.of("projectRoot", tempDir.resolve("missing-project").toString()));
        assertNotNull(missing);
    }

    @Test
    void analyzeDriftOutputFormats() throws Exception {
        Path backend = module("backend-drift");
        Path vaadin = module("ui-drift");
        DriftConsolidatedConfig cfg = new DriftConsolidatedConfig();
        String summary = call(cfg.analyzeDrift(), Map.of("backendRoot", backend.toString(), "vaadinRoot", vaadin.toString(), "outputFormat", "summary"));
        assertNotNull(summary);
        assertFalse(summary.isBlank());
        assertTrue(summary.contains("=== Drift Report ==="));
        assertFalse(summary.contains("=== JSON Report ==="));

        String json = call(cfg.analyzeDrift(), Map.of("backendRoot", backend.toString(), "vaadinRoot", vaadin.toString(), "outputFormat", "json"));
        assertNotNull(json);
        assertFalse(json.isBlank());
        assertTrue(json.contains("=== JSON Report ==="));
        assertFalse(json.contains("=== Drift Report ==="));

        Path outFile = tempDir.resolve("drift.json");
        String both = call(cfg.analyzeDrift(), Map.of("backendRoot", backend.toString(), "vaadinRoot", vaadin.toString(), "outputFormat", "both", "outputFile", outFile.toString()));
        assertTrue(both.contains("JSON report written to:") || both.contains("Failed to write JSON report"));
        if (both.contains("JSON report written to:")) {
            assertTrue(Files.exists(outFile));
            assertTrue(Files.size(outFile) > 0);
        }
        assertTrue(both.contains("=== Drift Report ==="));

        String incremental = call(cfg.analyzeDrift(), Map.of("backendRoot", backend.toString(), "vaadinRoot", vaadin.toString(), "incremental", true, "cacheDir", tempDir.resolve("cache").toString(), "outputFormat", "summary"));
        assertTrue(incremental.contains("=== Drift Report ==="));
    }

    @Test
    void verifyCrossTierReturnsSummary() throws Exception {
        Path backend = module("backend-ct");
        Path vaadin = module("ui-ct");
        DriftConsolidatedConfig cfg = new DriftConsolidatedConfig();
        String out = call(cfg.verifyCrossTier(), Map.of("backendRoot", backend.toString(), "vaadinRoot", vaadin.toString()));
        assertNotNull(out);
        assertFalse(out.isBlank());
    }
}
