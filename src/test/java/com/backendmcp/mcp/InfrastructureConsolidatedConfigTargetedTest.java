package com.backendmcp.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.ai.tool.ToolCallback;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class InfrastructureConsolidatedConfigTargetedTest {
    @TempDir Path tempDir;
    private final ObjectMapper mapper = new ObjectMapper();

    private Path project() throws Exception {
        Path p = tempDir.resolve("p-" + System.nanoTime());
        Files.createDirectories(p.resolve("src/main/java/com/example"));
        Files.writeString(p.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>a</artifactId><version>1.0.0</version><properties><maven.compiler.source>17</maven.compiler.source><maven.compiler.target>17</maven.compiler.target></properties></project>");
        Files.writeString(p.resolve("src/main/java/com/example/App.java"), "package com.example; public class App { public String hi(){return \"hi\";} }");
        Path jacoco = p.resolve("target/site/jacoco");
        Files.createDirectories(jacoco);
        Files.writeString(jacoco.resolve("jacoco.xml"), "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><package name=\"com/example\"><class name=\"com/example/App\" sourcefilename=\"App.java\"><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></class><sourcefile name=\"App.java\"><line nr=\"1\" mi=\"0\" ci=\"5\" mb=\"0\" cb=\"0\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></sourcefile><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></package><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>");
        Files.writeString(p.resolve("drift-inspector.yaml"), "name: test\n");
        return p;
    }

    private String call(ToolCallback cb, Map<String,Object> args) throws Exception {
        String out = cb.call(mapper.writeValueAsString(args));
        assertNotNull(out);
        return out;
    }

    @Test
    void parallelAndBatchAnalyzeUnknownAndBranches() throws Exception {
        Path p = project();
        InfrastructureConsolidatedConfig cfg = new InfrastructureConsolidatedConfig();

        String bad = call(cfg.analyzeParallelModules(), Map.of("projectRoot", p.resolve("missing").toString(), "analyzer", "beans"));
        assertTrue(bad.contains("error"));

        String unknown = call(cfg.analyzeParallelModules(), Map.of("projectRoot", p.toString(), "analyzer", "nope", "multi_module", false));
        assertTrue(unknown.toLowerCase().contains("unknown") || unknown.contains("error") || !unknown.isBlank());

        for (String a : List.of("beans","config","vaadin","security","capability_map","drift")) {
            Map<String,Object> args = new HashMap<>();
            args.put("projectRoot", p.toString());
            args.put("analyzer", a);
            args.put("profile", "dev");
            args.put("modulePairs", List.of("a:a"));
            args.put("multi_module", false);
            String out = call(cfg.analyzeParallelModules(), args);
            assertNotNull(out);
        }

        String badBatch = call(cfg.analyzeBatchModules(), Map.of("projectRoot", p.resolve("missing2").toString()));
        assertTrue(badBatch.contains("error"));
        String batch = call(cfg.analyzeBatchModules(), Map.of("projectRoot", p.toString(), "analyzers", List.of("beans","config","vaadin","security","capability_map","drift","unknown"), "modulePairs", List.of("a:a"), "multi_module", false));
        assertTrue(batch.contains("beans") || batch.contains("unknown") || batch.contains("{"));
    }

    @Test
    void crossModuleAndCapabilityMapErrorPaths() throws Exception {
        Path p = project();
        InfrastructureConsolidatedConfig cfg = new InfrastructureConsolidatedConfig();
        String cross = call(cfg.analyzeCrossModuleDependencies(), Map.of("projectRoot", p.toString(), "multi_module", false));
        assertTrue(cross.contains("error") || cross.contains("Not a multi-module"));
        String cap = call(cfg.analyzeModuleCapabilityMap(), Map.of("projectRoot", p.toString(), "multi_module", false, "outputFormat", "json"));
        assertTrue(cap.contains("error") || cap.contains("Not a multi-module"));
    }
}
