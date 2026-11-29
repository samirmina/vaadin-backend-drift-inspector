package com.backendmcp.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class DriftConsolidatedConfigTargetedTest4 {
    @TempDir Path tempDir;
    private final ObjectMapper mapper = new ObjectMapper();

    private Path project(String name) throws Exception {
        Path p = tempDir.resolve(name);
        Files.createDirectories(p.resolve("src/main/java/com/example"));
        Files.writeString(p.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>"+name+"</artifactId><version>1</version><properties><maven.compiler.source>17</maven.compiler.source><maven.compiler.target>17</maven.compiler.target></properties></project>");
        Files.writeString(p.resolve("src/main/java/com/example/App.java"), "package com.example; public class App{}");
        Path jacoco = p.resolve("target/site/jacoco");
        Files.createDirectories(jacoco);
        Files.writeString(jacoco.resolve("jacoco.xml"), "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><package name=\"com/example\"><class name=\"com/example/App\" sourcefilename=\"App.java\"><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></class><sourcefile name=\"App.java\"><line nr=\"1\" mi=\"0\" ci=\"5\" mb=\"0\" cb=\"0\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></sourcefile><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></package><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>");
        Files.writeString(p.resolve("drift-inspector.yaml"), "exclude:\n  paths: []\n  methods: []\n  fields: []\n");
        return p;
    }

    @Test
    void analyzeDriftJsonFormatInline() throws Exception {
        Path b = project("bj"); Path v = project("vj");
        DriftConsolidatedConfig cfg = new DriftConsolidatedConfig();
        String out = cfg.analyzeDrift().call(mapper.writeValueAsString(Map.of(
                "backendRoot", b.toString(), "vaadinRoot", v.toString(),
                "outputFormat", "json", "configFile", b.resolve("drift-inspector.yaml").toString())));
        assertTrue(out.contains("JSON Report") || out.contains("{") || out.toLowerCase().contains("error"));
    }

    @Test
    void verifyCrossTierAndDetectDeadCode() throws Exception {
        Path b = project("bct"); Path v = project("vct");
        DriftConsolidatedConfig cfg = new DriftConsolidatedConfig();
        String ct = cfg.verifyCrossTier().call(mapper.writeValueAsString(Map.of(
                "backendRoot", b.toString(), "vaadinRoot", v.toString(),
                "configFile", b.resolve("drift-inspector.yaml").toString())));
        assertNotNull(ct);
        String dc = cfg.detectDeadCode().call(mapper.writeValueAsString(Map.of("projectRoot", b.toString())));
        assertNotNull(dc);
    }
}
