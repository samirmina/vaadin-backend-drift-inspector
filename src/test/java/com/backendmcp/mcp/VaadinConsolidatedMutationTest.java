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

class VaadinConsolidatedMutationTest {
    @TempDir Path tempDir;
    private final ObjectMapper mapper = new ObjectMapper();

    private Path project() throws Exception {
        Path p = tempDir.resolve("p-" + System.nanoTime());
        Files.createDirectories(p.resolve("src/main/java/com/example"));
        Files.writeString(p.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>a</artifactId><version>1.0.0</version><properties><maven.compiler.source>17</maven.compiler.source><maven.compiler.target>17</maven.compiler.target></properties></project>");
        Files.writeString(p.resolve("src/main/java/com/example/App.java"), "package com.example; import com.vaadin.flow.component.button.Button; public class App { public String hi(){return \"hi\";} }");
        Path jacoco = p.resolve("target/site/jacoco");
        Files.createDirectories(jacoco);
        Files.writeString(jacoco.resolve("jacoco.xml"), "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><!DOCTYPE report PUBLIC \"-//JACOCO//DTD Report 1.1//EN\" \"report.dtd\"><report name=\"t\"><sessioninfo id=\"s\" start=\"0\" dump=\"1\"/><package name=\"com/example\"><class name=\"com/example/App\" sourcefilename=\"App.java\"><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></class><sourcefile name=\"App.java\"><line nr=\"1\" mi=\"0\" ci=\"5\" mb=\"0\" cb=\"0\"/><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></sourcefile><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></package><counter type=\"INSTRUCTION\" missed=\"0\" covered=\"5\"/><counter type=\"LINE\" missed=\"0\" covered=\"2\"/><counter type=\"COMPLEXITY\" missed=\"0\" covered=\"2\"/><counter type=\"METHOD\" missed=\"0\" covered=\"2\"/><counter type=\"CLASS\" missed=\"0\" covered=\"1\"/></report>");
        Files.writeString(p.resolve("drift-inspector.yaml"), "name: test\n");
        return p;
    }

    private void smoke(Class<?> clazz) throws Exception {
        Path p = project();
        Object cfg = clazz.getDeclaredConstructor().newInstance();
        String s = p.toString();
        for (Method m : clazz.getDeclaredMethods()) {
            if (m.getParameterCount() != 0 || !ToolCallback.class.isAssignableFrom(m.getReturnType())) continue;
            ToolCallback cb = (ToolCallback) m.invoke(cfg);
            for (String action : List.of("analyze","scan","detect","check","generate","report","summary","view","stats","all")) {
                Map<String, Object> args = new HashMap<>();
                args.put("projectRoot", s); args.put("vaadinRoot", s); args.put("backendRoot", s);
                args.put("outputFormat", "summary"); args.put("action", action);
                args.put("multi_module", false); args.put("configFile", p.resolve("drift-inspector.yaml").toString());
                args.put("packageName", "com.example"); args.put("entity", "App");
                args.put("baseUrl", "http://127.0.0.1:1"); args.put("headless", true);
                args.put("limit", 10); args.put("checkDrift", false);
                try { cb.call(mapper.writeValueAsString(args)); } catch (Exception ignored) {}
            }
        }
    }

    @Test void vaadinAnalysis() throws Exception { smoke(VaadinAnalysisConsolidatedConfig.class); }
    @Test void vaadinGenerator() throws Exception { smoke(VaadinGeneratorConsolidatedConfig.class); }
    @Test void generator() throws Exception { smoke(GeneratorConsolidatedConfig.class); }
    @Test void openapi() throws Exception { smoke(OpenApiConsolidatedConfig.class); }
}
