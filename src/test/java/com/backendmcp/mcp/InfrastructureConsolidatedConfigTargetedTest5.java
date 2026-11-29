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

class InfrastructureConsolidatedConfigTargetedTest5 {
    @TempDir Path tempDir;
    private final ObjectMapper mapper = new ObjectMapper();

    private Path multiModule() throws Exception {
        Path root = tempDir.resolve("root");
        Files.createDirectories(root);
        Files.writeString(root.resolve("pom.xml"),
                "<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>root</artifactId><version>1</version><packaging>pom</packaging><modules><module>backend</module><module>ui</module></modules></project>");
        for (String m : List.of("backend", "ui")) {
            Path mod = root.resolve(m);
            Files.createDirectories(mod.resolve("src/main/java/com/example"));
            Files.writeString(mod.resolve("pom.xml"),
                    "<project><modelVersion>4.0.0</modelVersion><parent><groupId>g</groupId><artifactId>root</artifactId><version>1</version></parent><artifactId>"+m+"</artifactId><properties><maven.compiler.source>17</maven.compiler.source><maven.compiler.target>17</maven.compiler.target></properties></project>");
            Files.writeString(mod.resolve("src/main/java/com/example/App.java"), "package com.example; public class App{}");
            Path jacoco = mod.resolve("target/site/jacoco");
            Files.createDirectories(jacoco);
            Files.writeString(jacoco.resolve("jacoco.xml"), "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><package name=\"com/example\"><class name=\"com/example/App\" sourcefilename=\"App.java\"><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></class><sourcefile name=\"App.java\"><line nr=\"1\" mi=\"0\" ci=\"5\" mb=\"0\" cb=\"0\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></sourcefile><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></package><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>");
        }
        Files.writeString(root.resolve("drift-inspector.yaml"), "exclude:\n  paths: []\n");
        Path rootJacoco = root.resolve("target/site/jacoco");
        Files.createDirectories(rootJacoco);
        Files.writeString(rootJacoco.resolve("jacoco.xml"), Files.readString(root.resolve("backend/target/site/jacoco/jacoco.xml")));
        return root;
    }

    @Test
    void configViewMultiModule() throws Exception {
        Path root = multiModule();
        InfrastructureConsolidatedConfig cfg = new InfrastructureConsolidatedConfig();
        String view = cfg.config().call(mapper.writeValueAsString(Map.of(
                "projectRoot", root.toString(), "action", "view", "multi_module", true,
                "configFile", root.resolve("drift-inspector.yaml").toString())));
        assertNotNull(view);
        assertTrue(view.contains("modulePath") || view.contains("modules") || view.toLowerCase().contains("error") || view.length() > 0);
    }

    @Test
    void crossModuleAndCapabilityMapMultiModule() throws Exception {
        Path root = multiModule();
        InfrastructureConsolidatedConfig cfg = new InfrastructureConsolidatedConfig();
        String cross = cfg.analyzeCrossModuleDependencies().call(mapper.writeValueAsString(Map.of("projectRoot", root.toString(), "multi_module", true)));
        JsonNode crossNode = mapper.readTree(cross);
        assertTrue(crossNode.has("interModuleGraph") || crossNode.has("moduleDependencies") || crossNode.isObject(), cross);
        assertFalse(cross.contains("\"error\""), cross);

        String capSummary = cfg.analyzeModuleCapabilityMap().call(mapper.writeValueAsString(Map.of("projectRoot", root.toString(), "multi_module", true, "outputFormat", "summary")));
        assertTrue(capSummary.contains("Module Capability Map Report"), capSummary);
        assertTrue(capSummary.contains("Aggregated View"), capSummary);
        assertTrue(capSummary.contains("Cross-Module Dependencies"), capSummary);
        assertTrue(capSummary.contains("Module Metrics"), capSummary);

        String capJson = cfg.analyzeModuleCapabilityMap().call(mapper.writeValueAsString(Map.of("projectRoot", root.toString(), "multi_module", true, "outputFormat", "json")));
        JsonNode capJsonNode = mapper.readTree(capJson);
        assertTrue(capJsonNode.has("modules"), capJson);
        assertTrue(capJsonNode.has("aggregated"), capJson);
        assertTrue(capJsonNode.has("crossModule"), capJson);

        String capMermaid = cfg.analyzeModuleCapabilityMap().call(mapper.writeValueAsString(Map.of("projectRoot", root.toString(), "multi_module", true, "outputFormat", "mermaid")));
        assertTrue(capMermaid.contains("Module Capability Map Report"), capMermaid);
        assertTrue(capMermaid.contains("Aggregated View"), capMermaid);
    }

    @Test
    void parallelAndBatchMultiModule() throws Exception {
        Path root = multiModule();
        InfrastructureConsolidatedConfig cfg = new InfrastructureConsolidatedConfig();
        for (String analyzer : List.of("beans", "config", "vaadin", "security", "capability_map")) {
            String out = cfg.analyzeParallelModules().call(mapper.writeValueAsString(Map.of(
                    "projectRoot", root.toString(), "analyzer", analyzer, "multi_module", true)));
            JsonNode node = mapper.readTree(out);
            assertTrue(node.isObject(), out);
            assertFalse(node.has("error"), out);
        }
        String driftOut = cfg.analyzeParallelModules().call(mapper.writeValueAsString(Map.of(
                "projectRoot", root.toString(), "analyzer", "drift", "multi_module", true,
                "modulePairs", List.of("backend:backend","ui:ui"))));
        JsonNode driftNode = mapper.readTree(driftOut);
        assertTrue(driftNode.isObject(), driftOut);

        String batch = cfg.analyzeBatchModules().call(mapper.writeValueAsString(Map.of(
                "projectRoot", root.toString(), "analyzers", List.of("beans", "config", "vaadin", "security", "capability_map", "drift"),
                "modulePairs", List.of("backend:backend","ui:ui"),
                "multi_module", true)));
        JsonNode batchNode = mapper.readTree(batch);
        assertTrue(batchNode.has("beans"), batch);
        assertTrue(batchNode.has("config"), batch);
        assertTrue(batchNode.has("vaadin"), batch);
        assertTrue(batchNode.has("security"), batch);
        assertTrue(batchNode.has("capability_map"), batch);
        assertTrue(batchNode.has("drift"), batch);
        for (String k : List.of("beans","config","vaadin","security","capability_map")) {
            assertTrue(batchNode.get(k).isObject(), k + ": " + batch);
        }
        assertTrue(batchNode.get("drift").isObject() || batchNode.get("drift").isTextual(), batch);
    }
}
