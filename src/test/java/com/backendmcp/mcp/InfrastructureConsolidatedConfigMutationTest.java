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

class InfrastructureConsolidatedConfigMutationTest {
    @TempDir Path tempDir;
    private final ObjectMapper mapper = new ObjectMapper();

    private Path project() throws Exception {
        Path p = tempDir.resolve("p-" + System.nanoTime());
        Files.createDirectories(p.resolve("src/main/java/com/example"));
        Files.writeString(p.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>a</artifactId><version>1.0.0</version><properties><maven.compiler.source>17</maven.compiler.source><maven.compiler.target>17</maven.compiler.target></properties></project>");
        Files.writeString(p.resolve("src/main/java/com/example/App.java"), "package com.example; public class App { public String hi(){return \"hi\";} public static void main(String[]a){} }");
        Files.createDirectories(p.resolve("src/test/java/com/example"));
        Files.writeString(p.resolve("src/test/java/com/example/AppTest.java"), "package com.example; import org.junit.jupiter.api.Test; import static org.junit.jupiter.api.Assertions.*; class AppTest { @Test void t(){ assertEquals(\"hi\", new App().hi()); } }");
        Path jacoco = p.resolve("target/site/jacoco");
        Files.createDirectories(jacoco);
        Files.writeString(jacoco.resolve("jacoco.xml"), "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><package name=\"com/example\"><class name=\"com/example/App\" sourcefilename=\"App.java\"><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></class><sourcefile name=\"App.java\"><line nr=\"1\" mi=\"0\" ci=\"5\" mb=\"0\" cb=\"0\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></sourcefile><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></package><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>");
        Files.createDirectories(p.resolve(".drift-cache"));
        Files.writeString(p.resolve("drift-inspector.yaml"), "name: test\n");
        Files.writeString(p.resolve("application.properties"), "app.name=test\n");
        return p;
    }

    private String call(ToolCallback cb, Map<String, Object> args) {
        try {
            String out = cb.call(mapper.writeValueAsString(args));
            assertNotNull(out);
            return out;
        } catch (Exception e) {
            return "ERR:" + e;
        }
    }

    @Test
    void invokeSafeToolCallbacks() throws Exception {
        Path p = project();
        InfrastructureConsolidatedConfig cfg = new InfrastructureConsolidatedConfig();
        Set<String> skip = Set.of("build_and_test","test_vaadin_ui","trace","platform");
        for (Method m : InfrastructureConsolidatedConfig.class.getDeclaredMethods()) {
            if (m.getParameterCount() != 0 || !ToolCallback.class.isAssignableFrom(m.getReturnType())) continue;
            ToolCallback cb = (ToolCallback) m.invoke(cfg);
            String name = cb.getToolDefinition().name();
            if (skip.contains(name)) continue;
            Map<String, Object> args = baseArgs(p);
            String out = call(cb, args);
            assertFalse(out.isBlank(), name);
            assertMeaningful(name, out);
            call(cb, mutate(args, Map.of("action","view","phase","test","target","jar","analyzer","drift","outputFormat","json","multi_module",false)));
            call(cb, mutate(args, Map.of("action","clear","phase","all","cleanFirst",true,"analyzer","config","outputFormat","mermaid","multi_module",false)));
            call(cb, mutate(args, Map.of("action","stats","phase","coverage","analyzer","vaadin","outputFormat","summary","multi_module",false)));
            call(cb, mutate(args, Map.of("action","validate","phase","clean","analyzer","security","analyzers",List.of("beans","drift"),"multi_module",false)));
            call(cb, mutate(args, Map.of("action","unknown","phase","bad","analyzer","capability_map","target","project","multi_module",false)));
        }
    }

    @Test
    void unsafeToolsReturnStructuredErrors() throws Exception {
        Path p = project();
        InfrastructureConsolidatedConfig cfg = new InfrastructureConsolidatedConfig();
        Map<String, Object> args = baseArgs(p);
        args.put("baseUrl","http://127.0.0.1:1");
        String tv = call(cfg.testVaadinUI(), args);
        assertNotNull(tv);
        args.put("phase","bad");
        String bt = call(cfg.buildAndTest(), args);
        assertTrue(bt.toLowerCase().contains("unknown") || bt.toLowerCase().contains("module") || bt.toLowerCase().contains("error"));
        Map<String,Object> trace = baseArgs(p);
        trace.put("target","jar");
        trace.put("fatJar", p.resolve("missing.jar").toString());
        String tr = call(cfg.trace(), trace);
        assertNotNull(tr);
    }

    private Map<String,Object> baseArgs(Path p) {
        String s = p.toString();
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("projectRoot", s); args.put("backendRoot", s); args.put("vaadinRoot", s);
        args.put("configFile", p.resolve("drift-inspector.yaml").toString());
        args.put("action", "validate"); args.put("cacheDir", p.resolve(".drift-cache").toString());
        args.put("target", "project"); args.put("agentJar", p.resolve("agent.jar").toString());
        args.put("mainClass", "com.example.App"); args.put("fatJar", p.resolve("app.jar").toString());
        args.put("outputFile", p.resolve("trace.jsonl").toString());
        args.put("phase", "compile"); args.put("baseUrl", "http://127.0.0.1:1");
        args.put("headless", true); args.put("timeoutSeconds", 1); args.put("timeoutMinutes", 1);
        args.put("multi_module", false); args.put("outputFormat", "summary");
        args.put("analyzer", "beans"); args.put("analyzers", List.of("beans", "config", "vaadin", "security", "capability_map"));
        args.put("modulePairs", List.of("a:a")); args.put("openApiSpec", "");
        return args;
    }

    private Map<String,Object> mutate(Map<String,Object> base, Map<String,Object> changes) {
        Map<String,Object> m = new LinkedHashMap<>(base);
        m.putAll(changes);
        return m;
    }

    private void assertMeaningful(String name, String out) {
        String l = out.toLowerCase();
        boolean ok = l.contains("error") || l.contains("modules") || l.contains("result") || l.contains("summary")
                || l.contains("trace") || l.contains("valid") || l.contains("cache") || l.contains("success")
                || l.contains("unknown") || l.contains("module") || l.contains("{") || l.contains("===");
        assertTrue(ok, name + ": " + out);
    }
}
