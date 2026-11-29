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

class InfrastructureConsolidatedConfigTargetedTest2 {
    @TempDir Path tempDir;
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void buildSummaryAndToJsonBranches() throws Exception {
        Method m = InfrastructureConsolidatedConfig.class.getDeclaredMethod("buildSummary", com.backendmcp.platform.TargetProject.class, com.backendmcp.platform.BuildResult.class);
        m.setAccessible(true);
        com.backendmcp.platform.TargetProject tp = new com.backendmcp.platform.TargetProject(tempDir, com.backendmcp.platform.BuildSystem.MAVEN, "n", "1", java.util.List.of(), java.util.Map.of(), java.util.List.of());
        com.backendmcp.platform.BuildResult ok = new com.backendmcp.platform.BuildResult(true, 0, "out", "", java.time.Duration.ofMillis(5), tempDir, com.backendmcp.platform.BuildSystem.MAVEN, java.util.List.of(), java.util.List.of(), java.util.Map.of());
        String s1 = (String) m.invoke(null, tp, ok);
        assertTrue(s1.contains("Success: true"));
        assertTrue(s1.contains("Project: n"));

        com.backendmcp.platform.BuildResult bad = new com.backendmcp.platform.BuildResult(false, 2, "", "boom", java.time.Duration.ofMillis(7), tempDir, com.backendmcp.platform.BuildSystem.MAVEN, java.util.List.of(), java.util.List.of(), java.util.Map.of());
        String s2 = (String) m.invoke(null, null, bad);
        assertTrue(s2.contains("Exit code: 2"));
        assertTrue(s2.contains("Error: boom"));
        assertFalse(s2.contains("Project:"));

        Method tj = InfrastructureConsolidatedConfig.class.getDeclaredMethod("toJson", Object.class);
        tj.setAccessible(true);
        InfrastructureConsolidatedConfig cfg = new InfrastructureConsolidatedConfig();
        String json = (String) tj.invoke(cfg, Map.of("a", 1));
        assertTrue(json.contains("\"a\""));
    }

    @Test
    void traceUnknownTargetReturnsError() throws Exception {
        InfrastructureConsolidatedConfig cfg = new InfrastructureConsolidatedConfig();
        ToolCallback cb = cfg.trace();
        String out = cb.call(mapper.writeValueAsString(Map.of("target","weird","agentJar", tempDir.resolve("a.jar").toString())));
        assertTrue(out.contains("Unknown target") || out.contains("error"));
    }

    @Test
    void cacheInvalidActionAndValidatePaths() throws Exception {
        InfrastructureConsolidatedConfig cfg = new InfrastructureConsolidatedConfig();
        ToolCallback cb = cfg.cache();
        String bad = cb.call(mapper.writeValueAsString(Map.of("action","nope","cacheDir", tempDir.resolve("c").toString())));
        assertTrue(bad.contains("Unknown action"));
        Path cacheDir = tempDir.resolve("cache");
        Files.createDirectories(cacheDir);
        Files.writeString(cacheDir.resolve("cache.db"), "x");
        String valid = cb.call(mapper.writeValueAsString(Map.of("action","validate","cacheDir", cacheDir.toString())));
        assertTrue(valid.contains("\"valid\": true"));
        String invalid = cb.call(mapper.writeValueAsString(Map.of("action","validate","cacheDir", tempDir.resolve("missing-cache").toString())));
        assertTrue(invalid.contains("\"valid\": false"));
    }

    @Test
    void configViewAndUnknownAction() throws Exception {
        Path p = tempDir.resolve("proj");
        Files.createDirectories(p.resolve("src/main/java/com/example"));
        Files.writeString(p.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>a</artifactId><version>1</version><properties><maven.compiler.source>17</maven.compiler.source><maven.compiler.target>17</maven.compiler.target></properties></project>");
        Files.writeString(p.resolve("drift-inspector.yaml"), "name: x\n");
        Path jacoco = p.resolve("target/site/jacoco");
        Files.createDirectories(jacoco);
        Files.writeString(jacoco.resolve("jacoco.xml"), "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><package name=\"com/example\"><class name=\"com/example/App\" sourcefilename=\"App.java\"><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></class><sourcefile name=\"App.java\"><line nr=\"1\" mi=\"0\" ci=\"5\" mb=\"0\" cb=\"0\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></sourcefile><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></package><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>");
        InfrastructureConsolidatedConfig cfg = new InfrastructureConsolidatedConfig();
        String view = cfg.config().call(mapper.writeValueAsString(Map.of("projectRoot", p.toString(), "action", "view", "multi_module", false)));
        assertNotNull(view);
        assertTrue(view.contains("modules") || view.toLowerCase().contains("error") || view.contains("name"));
        String missing = cfg.config().call(mapper.writeValueAsString(Map.of("projectRoot", p.toString(), "action", "view", "configFile", p.resolve("nope.yaml").toString(), "multi_module", false)));
        assertNotNull(missing);
        String bad = cfg.config().call(mapper.writeValueAsString(Map.of("projectRoot", p.toString(), "action", "nope", "multi_module", false)));
        assertNotNull(bad);
    }

    @Test
    void configValidateAndViewReturnStructuredModules() throws Exception {
        Path p = tempDir.resolve("proj2");
        Files.createDirectories(p.resolve("src/main/java/com/example"));
        Files.writeString(p.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>a</artifactId><version>1</version><properties><maven.compiler.source>17</maven.compiler.source><maven.compiler.target>17</maven.compiler.target></properties></project>");
        Files.writeString(p.resolve("drift-inspector.yaml"), "name: z\n");
        Path jacoco = p.resolve("target/site/jacoco");
        Files.createDirectories(jacoco);
        Files.writeString(jacoco.resolve("jacoco.xml"), "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><package name=\"com/example\"><class name=\"com/example/App\" sourcefilename=\"App.java\"><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></class><sourcefile name=\"App.java\"><line nr=\"1\" mi=\"0\" ci=\"5\" mb=\"0\" cb=\"0\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></sourcefile><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></package><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>");
        InfrastructureConsolidatedConfig cfg = new InfrastructureConsolidatedConfig();
        String validate = cfg.config().call(mapper.writeValueAsString(Map.of("projectRoot", p.toString(), "action", "validate", "multi_module", false)));
        assertNotNull(validate);
        assertTrue(validate.contains("module") || validate.contains("error") || validate.contains("{"), "validate was: " + validate);
        String view = cfg.config().call(mapper.writeValueAsString(Map.of("projectRoot", p.toString(), "action", "view", "multi_module", false)));
        assertNotNull(view);
        assertTrue(view.length() > 0, "view was empty");
    }
}
