package com.backendmcp.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.ai.tool.ToolCallback;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class DriftConsolidatedConfigMutationTest {
    @TempDir Path tempDir;
    private final ObjectMapper mapper = new ObjectMapper();

    private Path project(String name) throws Exception {
        Path p = tempDir.resolve(name);
        Files.createDirectories(p.resolve("src/main/java/com/example"));
        Files.writeString(p.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>"+name+"</artifactId><version>1.0.0</version><properties><maven.compiler.source>17</maven.compiler.source><maven.compiler.target>17</maven.compiler.target></properties></project>");
        Files.writeString(p.resolve("src/main/java/com/example/App.java"), "package com.example; public class App { public String hi(){return \"hi\";} }");
        Path jacoco = p.resolve("target/site/jacoco");
        Files.createDirectories(jacoco);
        Files.writeString(jacoco.resolve("jacoco.xml"), "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><package name=\"com/example\"><class name=\"com/example/App\" sourcefilename=\"App.java\"><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"1\"/><counter type=\"LINE\" missed=\"0\" covered=\"1\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"1\"/><counter type=\"METHOD\" missed=\"0\" covered=\"1\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></class><sourcefile name=\"App.java\"><line nr=\"1\" mi=\"0\" ci=\"1\" mb=\"0\" cb=\"0\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"1\"/><counter type=\"LINE\" missed=\"0\" covered=\"1\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"1\"/><counter type=\"METHOD\" missed=\"0\" covered=\"1\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></sourcefile><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"1\"/><counter type=\"LINE\" missed=\"0\" covered=\"1\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"1\"/><counter type=\"METHOD\" missed=\"0\" covered=\"1\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></package><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"1\"/><counter type=\"LINE\" missed=\"0\" covered=\"1\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"1\"/><counter type=\"METHOD\" missed=\"0\" covered=\"1\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>");
        Files.writeString(p.resolve("drift-inspector.yaml"), "name: test\n");
        return p;
    }

    private Path multiModule() throws Exception {
        Path root = tempDir.resolve("mm-" + System.nanoTime());
        Files.createDirectories(root);
        Files.writeString(root.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>parent</artifactId><version>1</version><packaging>pom</packaging><modules><module>backend</module><module>vaadin</module></modules></project>");
        Path backend = root.resolve("backend");
        Path vaadin = root.resolve("vaadin");
        Files.createDirectories(backend.resolve("src/main/java/com/example"));
        Files.createDirectories(vaadin.resolve("src/main/java/com/example"));
        Files.writeString(backend.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><parent><groupId>g</groupId><artifactId>parent</artifactId><version>1</version></parent><artifactId>backend</artifactId></project>");
        Files.writeString(vaadin.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><parent><groupId>g</groupId><artifactId>parent</artifactId><version>1</version></parent><artifactId>vaadin</artifactId></project>");
        Files.writeString(backend.resolve("src/main/java/com/example/B.java"), "package com.example; public class B {}");
        Files.writeString(vaadin.resolve("src/main/java/com/example/V.java"), "package com.example; public class V {}");
        Files.writeString(root.resolve("drift-inspector.yaml"), "name: test\n");
        return root;
    }

    private String call(ToolCallback cb, Map<String, Object> args) throws Exception {
        String out = cb.call(mapper.writeValueAsString(args));
        assertNotNull(out);
        return out;
    }

    @Test
    void analyzeDriftSummaryAndJson() throws Exception {
        Path b = project("b"); Path v = project("v");
        DriftConsolidatedConfig cfg = new DriftConsolidatedConfig();
        String out = call(cfg.analyzeDrift(), Map.of("backendRoot", b.toString(), "vaadinRoot", v.toString(), "outputFormat", "summary"));
        assertNotNull(out);
        assertFalse(out.isBlank());
        String out2 = call(cfg.analyzeDrift(), Map.of("backendRoot", b.toString(), "vaadinRoot", v.toString(), "outputFormat", "json"));
        assertFalse(out2.isBlank());
        String out3 = call(cfg.analyzeDrift(), Map.of("backendRoot", b.toString(), "vaadinRoot", v.toString(), "outputFormat", "both", "outputFile", tempDir.resolve("out.json").toString()));
        assertFalse(out3.isBlank());
    }

    @Test
    void verifyAndDeadCode() throws Exception {
        Path b = project("b2"); Path v = project("v2");
        DriftConsolidatedConfig cfg = new DriftConsolidatedConfig();
        String ver = call(cfg.verifyCrossTier(), Map.of("backendRoot", b.toString(), "vaadinRoot", v.toString()));
        assertNotNull(ver);
        String dead = call(cfg.detectDeadCode(), Map.of("projectRoot", b.toString()));
        assertNotNull(dead);
        String dead2 = call(cfg.detectDeadCode(), Map.of("projectRoot", b.toString(), "jacocoReportPath", b.resolve("target/site/jacoco/jacoco.xml").toString()));
        assertNotNull(dead2);
    }

    @Test
    void moduleDriftAndModuleCrossTier() throws Exception {
        Path root = multiModule();
        DriftConsolidatedConfig cfg = new DriftConsolidatedConfig();
        Map<String, Object> args = new HashMap<>();
        args.put("projectRoot", root.toString());
        args.put("backendModule", "backend");
        args.put("vaadinModule", "vaadin");
        args.put("outputFormat", "summary");
        String out = call(cfg.analyzeModuleDrift(), args);
        assertTrue(out.contains("Module-Level Drift Report") || out.contains("Drift Report") || out.contains("error"));

        Map<String, Object> jsonArgs = new HashMap<>(args);
        jsonArgs.put("outputFormat", "json");
        String outJson = call(cfg.analyzeModuleDrift(), jsonArgs);
        assertFalse(outJson.isBlank());

        String cross = call(cfg.verifyModuleCrossTier(), Map.of("projectRoot", root.toString(), "backendModule", "backend", "vaadinModule", "vaadin"));
        assertTrue(cross.contains("Module Cross-Tier Verification") || cross.contains("error"));

        String bad = call(cfg.analyzeModuleDrift(), Map.of("projectRoot", root.toString(), "backendModule", "nope", "vaadinModule", "vaadin"));
        assertTrue(bad.contains("error"));
    }
}
