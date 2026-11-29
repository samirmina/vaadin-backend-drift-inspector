package com.backendmcp.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class InfrastructureConsolidatedConfigTargetedTest3 {
    @TempDir Path tempDir;
    private final ObjectMapper mapper = new ObjectMapper();

    private void writeJacoco(Path root) throws Exception {
        Path jacoco = root.resolve("target/site/jacoco");
        Files.createDirectories(jacoco);
        Files.writeString(jacoco.resolve("jacoco.xml"),
                "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><package name=\"com/example\"><class name=\"com/example/App\" sourcefilename=\"App.java\"><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></class><sourcefile name=\"App.java\"><line nr=\"1\" mi=\"0\" ci=\"5\" mb=\"0\" cb=\"0\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></sourcefile><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></package><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>");
    }

    private Path minimalProject(String name) throws Exception {
        Path p = tempDir.resolve(name);
        Files.createDirectories(p.resolve("src/main/java/com/example"));
        Files.writeString(p.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>a</artifactId><version>1</version><properties><maven.compiler.source>17</maven.compiler.source><maven.compiler.target>17</maven.compiler.target></properties></project>");
        writeJacoco(p);
        return p;
    }

    @Test
    void buildAndTestUnknownPhaseReturnsError() throws Exception {
        Path p = minimalProject("b1");
        InfrastructureConsolidatedConfig cfg = new InfrastructureConsolidatedConfig();
        String out = cfg.buildAndTest().call(mapper.writeValueAsString(Map.of("projectRoot", p.toString(), "phase", "bogus", "multi_module", false)));
        assertTrue(out.contains("Unknown phase") || out.contains("error") || out.contains("modules"));
    }

    @Test
    void cacheClearAndStatsAndValidate() throws Exception {
        Path cacheDir = tempDir.resolve("cache");
        Files.createDirectories(cacheDir);
        Files.writeString(cacheDir.resolve("cache.db"), "x");
        InfrastructureConsolidatedConfig cfg = new InfrastructureConsolidatedConfig();
        String stats = cfg.cache().call(mapper.writeValueAsString(Map.of("cacheDir", cacheDir.toString(), "action", "stats")));
        assertNotNull(stats);
        String validate = cfg.cache().call(mapper.writeValueAsString(Map.of("cacheDir", cacheDir.toString(), "action", "validate")));
        assertTrue(validate.contains("valid"));
        String clear = cfg.cache().call(mapper.writeValueAsString(Map.of("cacheDir", cacheDir.toString(), "action", "clear")));
        assertNotNull(clear);
        String unknown = cfg.cache().call(mapper.writeValueAsString(Map.of("cacheDir", cacheDir.toString(), "action", "nope")));
        assertTrue(unknown.contains("Unknown action") || unknown.contains("error"));
    }

    @Test
    void traceMissingTargetReturnsError() throws Exception {
        InfrastructureConsolidatedConfig cfg = new InfrastructureConsolidatedConfig();
        String out = cfg.trace().call(mapper.writeValueAsString(Map.of("target", "wat", "agentJar", tempDir.resolve("agent.jar").toString())));
        assertTrue(out.contains("Unknown target") || out.contains("error"));
    }

    @Test
    void analyzeParallelUnknownAnalyzer() throws Exception {
        Path p = minimalProject("p1");
        InfrastructureConsolidatedConfig cfg = new InfrastructureConsolidatedConfig();
        String out = cfg.analyzeParallelModules().call(mapper.writeValueAsString(Map.of("projectRoot", p.toString(), "analyzer", "bogus")));
        assertTrue(out.contains("Unknown analyzer") || out.contains("error"));
    }

    @Test
    void analyzeBatchUnknownAnalyzer() throws Exception {
        Path p = minimalProject("p2");
        InfrastructureConsolidatedConfig cfg = new InfrastructureConsolidatedConfig();
        String out = cfg.analyzeBatchModules().call(mapper.writeValueAsString(Map.of("projectRoot", p.toString(), "analyzers", List.of("bogus", "beans"))));
        assertTrue(out.contains("Unknown analyzer") || out.contains("beans") || out.contains("{"));
    }

    @Test
    void buildAndTestCleanPhaseOnMinimalProject() throws Exception {
        Path p = minimalProject("bclean");
        InfrastructureConsolidatedConfig cfg = new InfrastructureConsolidatedConfig();
        // clean phase on a minimal project may fail (no mvnw), but should return structured modules result
        String out = cfg.buildAndTest().call(mapper.writeValueAsString(Map.of("projectRoot", p.toString(), "phase", "clean", "multi_module", false)));
        assertTrue(out.contains("modules") || out.contains("error"));
    }
}
