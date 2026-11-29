package com.backendmcp.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ArchUnitConsolidatedConfigTargetedTest {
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
    void analyzeAllAndCategory() throws Exception {
        Path p = project();
        ArchUnitConsolidatedConfig cfg = new ArchUnitConsolidatedConfig();
        String all = cfg.analyzeArchitecture().call(mapper.writeValueAsString(Map.of("projectRoot", p.toString(), "multi_module", false)));
        com.fasterxml.jackson.databind.JsonNode allRoot = mapper.readTree(all);
        assertEquals("all", allRoot.path("modules").get(0).path("category").asText(), all);
        assertTrue(allRoot.path("modules").get(0).path("result").asText().contains("ArchUnit Analysis Report"), all);

        String cat = cfg.analyzeArchitecture().call(mapper.writeValueAsString(Map.of("projectRoot", p.toString(), "category", "architecture", "includeAll", false, "multi_module", false)));
        com.fasterxml.jackson.databind.JsonNode catRoot = mapper.readTree(cat);
        assertEquals("architecture", catRoot.path("modules").get(0).path("category").asText(), cat);
        assertTrue(catRoot.path("modules").get(0).path("result").asText().contains("ArchUnit Analysis Report"), cat);
    }

    @Test
    void multiModuleDiscoveryAndFallbackBranches() throws Exception {
        Path parent = tempDir.resolve("parent");
        Files.createDirectories(parent);
        Files.writeString(parent.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>parent</artifactId><version>1</version><packaging>pom</packaging><modules><module>m1</module></modules></project>");
        Path m1 = parent.resolve("m1");
        Files.createDirectories(m1.resolve("src/main/java/com/example"));
        Files.writeString(m1.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><parent><groupId>g</groupId><artifactId>parent</artifactId><version>1</version></parent><artifactId>m1</artifactId><properties><maven.compiler.source>17</maven.compiler.source><maven.compiler.target>17</maven.compiler.target></properties></project>");
        Files.writeString(m1.resolve("src/main/java/com/example/App.java"), "package com.example; public class App{}");
        writeJacoco(parent);
        writeJacoco(m1);
        ArchUnitConsolidatedConfig cfg = new ArchUnitConsolidatedConfig();
        String out = cfg.analyzeArchitecture().call(mapper.writeValueAsString(Map.of("projectRoot", parent.toString(), "multi_module", true)));
        com.fasterxml.jackson.databind.JsonNode root = mapper.readTree(out);
        assertTrue(root.path("modules").isArray());
        assertTrue(root.path("modules").size() >= 1);
        boolean sawM1 = false;
        for (com.fasterxml.jackson.databind.JsonNode n : root.path("modules")) if ("m1".equals(n.path("module").asText())) sawM1 = true;
        assertTrue(sawM1, out);

        String single = cfg.analyzeArchitecture().call(mapper.writeValueAsString(Map.of("projectRoot", parent.toString(), "multi_module", false)));
        com.fasterxml.jackson.databind.JsonNode singleRoot = mapper.readTree(single);
        assertEquals(1, singleRoot.path("modules").size());
        assertEquals("parent", singleRoot.path("modules").get(0).path("module").asText());
    }

    private void writeJacoco(Path p) throws Exception {
        Path jacoco = p.resolve("target/site/jacoco");
        Files.createDirectories(jacoco);
        Files.writeString(jacoco.resolve("jacoco.xml"), "<?xml version=\"1.0\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>");
    }

    @Test
    void analyzeArchitectureWithMultiModuleFalse() throws Exception {
        Path projectRoot = Files.createTempDirectory("arch-multi-false");
        try {
            Files.createDirectories(projectRoot.resolve("src/main/java/com/example"));
            Files.writeString(projectRoot.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>a</artifactId><version>1</version><properties><maven.compiler.source>17</maven.compiler.source><maven.compiler.target>17</maven.compiler.target></properties></project>");
            Files.writeString(projectRoot.resolve("src/main/java/com/example/A.java"), "package com.example; public class A {}");
            writeJacoco(projectRoot);
            ArchUnitConsolidatedConfig config = new ArchUnitConsolidatedConfig();
            String out = config.analyzeArchitecture().call(new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(Map.of("projectRoot", projectRoot.toString(), "multi_module", false, "category", "naming")));
            org.junit.jupiter.api.Assertions.assertTrue(out.contains("modules"));
        } finally {
            try (var walk = Files.walk(projectRoot)) { walk.sorted(java.util.Comparator.reverseOrder()).forEach(p -> { try { Files.deleteIfExists(p); } catch (Exception ignored) {} }); }
        }
    }

    @Test
    void multiModuleTrueNoProject() throws Exception {
        Path empty = Files.createTempDirectory("arch-empty");
        try {
            ArchUnitConsolidatedConfig cfg = new ArchUnitConsolidatedConfig();
            String out = cfg.analyzeArchitecture().call(new ObjectMapper().writeValueAsString(Map.of("projectRoot", empty.toString(), "multi_module", true, "category", "naming")));
            com.fasterxml.jackson.databind.JsonNode root = new ObjectMapper().readTree(out);
            org.junit.jupiter.api.Assertions.assertTrue(root.has("modules") || root.has("error"), out);
        } finally {
            try (var walk = Files.walk(empty)) { walk.sorted(java.util.Comparator.reverseOrder()).forEach(p -> { try { Files.deleteIfExists(p); } catch (Exception ignored) {} }); }
        }
    }

    @Test
    void toJsonErrorPath() throws Exception {
        ArchUnitConsolidatedConfig cfg = new ArchUnitConsolidatedConfig();
        java.lang.reflect.Method m = ArchUnitConsolidatedConfig.class.getDeclaredMethod("toJson", Object.class);
        m.setAccessible(true);
        Object bad = new Object() { public String getX() { throw new RuntimeException("boom"); } };
        String out = (String) m.invoke(cfg, bad);
        assertTrue(out.contains("boom"), out);
        assertTrue(out.contains("error"), out);
    }
}
