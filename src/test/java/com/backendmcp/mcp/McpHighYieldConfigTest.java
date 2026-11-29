package com.backendmcp.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.ai.tool.ToolCallback;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class McpHighYieldConfigTest {
    @TempDir Path tempDir;
    private final ObjectMapper mapper = new ObjectMapper();

    private Path projectWithCoverage() throws Exception {
        Path p = tempDir.resolve("p-" + System.nanoTime());
        Files.createDirectories(p.resolve("src/main/java/com/example"));
        Files.writeString(p.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>a</artifactId><version>1</version><properties><maven.compiler.source>17</maven.compiler.source><maven.compiler.target>17</maven.compiler.target></properties></project>");
        Files.writeString(p.resolve("src/main/java/com/example/App.java"), "package com.example; public class App { public String hi(){return \"hi\";} }");
        Path jacoco = p.resolve("target/site/jacoco");
        Files.createDirectories(jacoco);
        Files.writeString(jacoco.resolve("jacoco.xml"), "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><package name=\"com/example\"><class name=\"com/example/App\" sourcefilename=\"App.java\"><method name=\"hi\" desc=\"()Ljava/lang/String;\" line=\"1\"><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"1\"/><counter type=\"LINE\" missed=\"0\" covered=\"1\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"1\"/><counter type=\"METHOD\" missed=\"0\" covered=\"1\"/></method><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"1\"/><counter type=\"LINE\" missed=\"0\" covered=\"1\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"1\"/><counter type=\"METHOD\" missed=\"0\" covered=\"1\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></class><sourcefile name=\"App.java\"><line nr=\"1\" mi=\"0\" ci=\"1\" mb=\"0\" cb=\"0\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"1\"/><counter type=\"LINE\" missed=\"0\" covered=\"1\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"1\"/><counter type=\"METHOD\" missed=\"0\" covered=\"1\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></sourcefile><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"1\"/><counter type=\"LINE\" missed=\"0\" covered=\"1\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"1\"/><counter type=\"METHOD\" missed=\"0\" covered=\"1\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></package><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"1\"/><counter type=\"LINE\" missed=\"0\" covered=\"1\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"1\"/><counter type=\"METHOD\" missed=\"0\" covered=\"1\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>");
        return p;
    }

    private String call(ToolCallback t, Map<String,Object> args) throws Exception { return t.call(mapper.writeValueAsString(args)); }

    @Test
    void infrastructureExtraActions() throws Exception {
        Path p = projectWithCoverage();
        InfrastructureConsolidatedConfig cfg = new InfrastructureConsolidatedConfig();
        String cross = call(cfg.analyzeCrossModuleDependencies(), Map.of("projectRoot", p.toString()));
        assertNotNull(cross);
        String cap = call(cfg.analyzeModuleCapabilityMap(), Map.of("projectRoot", p.toString(), "outputFormat","summary","multi_module",true));
        assertNotNull(cap);
        String par = call(cfg.analyzeParallelModules(), Map.of("projectRoot", p.toString(), "analyzer","beans"));
        assertNotNull(par);
        String batch = call(cfg.analyzeBatchModules(), Map.of("projectRoot", p.toString(), "analyzers", List.of("beans","config")));
        assertNotNull(batch);
        String build = call(cfg.buildAndTest(), Map.of("projectRoot", p.toString(), "action","compile", "timeoutMinutes",1, "multi_module",false));
        assertNotNull(build);
    }

    @Test
    void springToolsConfig() throws Exception {
        Path p = projectWithCoverage();
        SpringToolsConfig cfg = new SpringToolsConfig();
        for (ToolCallback t : List.of(cfg.springFindBeans(), cfg.springFindEndpoints(), cfg.springValidateConfig())) {
            String out = call(t, Map.of("project_path", p.toString(), "projectRoot", p.toString(), "multi_module", false, "include_dependencies", true, "include_cycles", false, "group_by_controller", true, "profile",""));
            assertNotNull(out);
        }
    }

    @Test
    void vaadinConsolidatedModes() throws Exception {
        Path p = projectWithCoverage();
        VaadinAnalysisConsolidatedConfig a = new VaadinAnalysisConsolidatedConfig();
        for (String mode : List.of("full","user_flow","navigation","layout","styling","accessibility")) {
            String out = call(a.analyzeVaadin(), Map.of("vaadinRoot", p.toString(), "projectRoot", p.toString(), "mode", mode, "outputFormat","summary","multi_module",false));
            assertNotNull(out);
        }
        for (String check : List.of("styling","accessibility","all")) {
            String out = call(a.verifyVaadin(), Map.of("vaadinRoot", p.toString(), "projectRoot", p.toString(), "check", check, "multi_module",false));
            assertNotNull(out);
        }
        VaadinGeneratorConsolidatedConfig g = new VaadinGeneratorConsolidatedConfig();
        for (String type : List.of("theme","layout_system","navigation","components","accessibility_fixes","responsive_system")) {
            Map<String,Object> args = new java.util.LinkedHashMap<>();
            args.put("type", type); args.put("vaadinRoot", p.toString()); args.put("projectRoot", p.toString()); args.put("backendRoot", p.toString()); args.put("multi_module", false);
            String out = call(g.generateVaadin(), args);
            assertNotNull(out);
        }
    }
}
