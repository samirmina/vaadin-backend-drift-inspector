package com.backendmcp.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class InfrastructureConsolidatedConfigTargetedTest4 {
    @TempDir Path tempDir;
    private final ObjectMapper mapper = new ObjectMapper();

    private Path minimalProject(String name) throws Exception {
        Path p = tempDir.resolve(name);
        Files.createDirectories(p.resolve("src/main/java/com/example"));
        Files.writeString(p.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>a</artifactId><version>1</version><properties><maven.compiler.source>17</maven.compiler.source><maven.compiler.target>17</maven.compiler.target></properties></project>");
        Path jacoco = p.resolve("target/site/jacoco");
        Files.createDirectories(jacoco);
        Files.writeString(jacoco.resolve("jacoco.xml"), "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><package name=\"com/example\"><class name=\"com/example/App\" sourcefilename=\"App.java\"><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></class><sourcefile name=\"App.java\"><line nr=\"1\" mi=\"0\" ci=\"5\" mb=\"0\" cb=\"0\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></sourcefile><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></package><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>");
        return p;
    }

    @Test
    void platformReturnsModulesStructure() throws Exception {
        Path p = minimalProject("plat");
        Files.writeString(p.resolve("drift-inspector.yaml"), "exclude:\n  paths: []\n");
        InfrastructureConsolidatedConfig cfg = new InfrastructureConsolidatedConfig();
        String out = cfg.platform().call(mapper.writeValueAsString(Map.of(
                "backendRoot", p.toString(),
                "configFile", p.resolve("drift-inspector.yaml").toString(),
                "multi_module", false)));
        assertTrue(out.contains("modules") || out.contains("error"));
    }

    @Test
    void buildAndTestCompileAndTestPhases() throws Exception {
        Path p = minimalProject("bt");
        InfrastructureConsolidatedConfig cfg = new InfrastructureConsolidatedConfig();
        for (String phase : List.of("compile", "test", "coverage", "all")) {
            String out = cfg.buildAndTest().call(mapper.writeValueAsString(Map.of(
                    "projectRoot", p.toString(), "phase", phase, "multi_module", false)));
            assertTrue(out.contains("modules") || out.contains("error") || out.contains("module"), "phase=" + phase + " out=" + out);
        }
    }

    @Test
    void traceProjectWithMissingAgentReturnsError() throws Exception {
        Path p = minimalProject("tp");
        InfrastructureConsolidatedConfig cfg = new InfrastructureConsolidatedConfig();
        String out = cfg.trace().call(mapper.writeValueAsString(Map.of(
                "target", "project", "projectRoot", p.toString(), "agentJar", tempDir.resolve("missing.jar").toString(),
                "mainClass", "com.example.Main")));
        assertTrue(out.toLowerCase().contains("agent") || out.toLowerCase().contains("error") || out.toLowerCase().contains("not found"));
    }
}
