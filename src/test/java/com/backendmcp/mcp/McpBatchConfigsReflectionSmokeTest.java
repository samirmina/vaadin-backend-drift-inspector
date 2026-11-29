package com.backendmcp.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.ai.tool.ToolCallback;

import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class McpBatchConfigsReflectionSmokeTest {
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

    private Map<String, Object> baseArgs(Path p) {
        Map<String, Object> args = new LinkedHashMap<>();
        String s = p.toString();
        args.put("projectRoot", s);
        args.put("backendRoot", s);
        args.put("vaadinRoot", s);
        args.put("configFile", "drift-inspector.yaml");
        args.put("outputFormat", "summary");
        args.put("multi_module", false);
        args.put("incremental", false);
        args.put("checks", List.of("all"));
        args.put("mode", "both");
        args.put("parallel", false);
        args.put("type", "entity");
        args.put("action", "stats");
        args.put("cacheDir", p.resolve(".drift-cache").toString());
        args.put("target", "project");
        args.put("agentJar", p.resolve("agent.jar").toString());
        args.put("mainClass", "com.example.App");
        args.put("fatJar", p.resolve("app.jar").toString());
        args.put("iterations", 1);
        args.put("timeoutMinutes", 1);
        args.put("analyzer", "beans");
        args.put("analyzers", List.of("beans"));
        args.put("modulePairs", List.of());
        args.put("backendModule", "a");
        args.put("vaadinModule", "a");
        args.put("specFile", "");
        args.put("checkDrift", false);
        return args;
    }

    private void smokeConfig(Class<?> clazz) throws Exception {
        Path p = projectWithCoverage();
        Object cfg = clazz.getDeclaredConstructor().newInstance();
        Map<String, Object> args = baseArgs(p);
        String json = mapper.writeValueAsString(args);
        for (Method m : clazz.getDeclaredMethods()) {
            if (m.getParameterCount() == 0 && ToolCallback.class.isAssignableFrom(m.getReturnType())) {
                ToolCallback cb = (ToolCallback) m.invoke(cfg);
                assertNotNull(cb);
                assertNotNull(cb.getToolDefinition());
                assertNotNull(cb.getToolDefinition().name());
                String out = cb.call(json);
                assertNotNull(out, m.getName());
            }
        }
    }

    @Test void tier2Batch3() throws Exception { smokeConfig(Tier2Batch3ToolsConfig.class); }
    @Test void tier2Batch4() throws Exception { smokeConfig(Tier2Batch4ToolsConfig.class); }
    @Test void tier2Batch5() throws Exception { smokeConfig(Tier2Batch5ToolsConfig.class); }
    @Test void tier2Batch6() throws Exception { smokeConfig(Tier2Batch6ToolsConfig.class); }
    @Test void tier3Batch1() throws Exception { smokeConfig(Tier3Batch1ToolsConfig.class); }
    @Test void tier3Batch2() throws Exception { smokeConfig(Tier3Batch2ToolsConfig.class); }
    @Test void tier3Batch3() throws Exception { smokeConfig(Tier3Batch3ToolsConfig.class); }
    @Test void archUnitTools() throws Exception { smokeConfig(ArchUnitToolsConfig.class); }
    @Test void generatorTools() throws Exception { smokeConfig(GeneratorToolsConfig.class); }
    @Test void vaadinTools() throws Exception { smokeConfig(VaadinToolsConfig.class); }
    @Test void vaadinAnalysisConsolidated() throws Exception { smokeConfig(VaadinAnalysisConsolidatedConfig.class); }
    @Test void vaadinGeneratorConsolidated() throws Exception { smokeConfig(VaadinGeneratorConsolidatedConfig.class); }
    @Test void vaadinGeneratorTools() throws Exception { smokeConfig(VaadinGeneratorToolsConfig.class); }
}
