package com.backendmcp.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.ai.tool.ToolCallback;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class QualityAnalyzerConsolidatedConfigMutationTest {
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
        return p;
    }

    private String call(ToolCallback cb, Map<String, Object> args) throws Exception {
        String out = cb.call(mapper.writeValueAsString(args));
        assertNotNull(out);
        return out;
    }

    @Test
    void eachCheckRuns() throws Exception {
        Path p = project();
        QualityAnalyzerConsolidatedConfig cfg = new QualityAnalyzerConsolidatedConfig();
        ToolCallback cb = cfg.analyzeQuality();
        Map<String,String> checks = new LinkedHashMap<>();
        checks.put("config_properties","Configuration Properties");
        checks.put("i18n","Internationalization");
        checks.put("rate_limiting","Rate Limiting");
        checks.put("logging","Logging");
        checks.put("health","Health");
        checks.put("db_pool","Database Connection Pool");
        checks.put("session_csrf","Session");
        checks.put("cors","CORS");
        checks.put("file_upload","File Upload");
        checks.put("websocket","WebSocket");
        checks.put("messaging","Messaging");
        checks.put("scheduled_tasks","Scheduled");
        checks.put("retry_timeout","Retry");
        checks.put("pagination_sorting","Pagination");
        checks.put("auditing_soft_delete","Auditing");
        checks.put("api_versioning","API Versioning");
        checks.put("backward_compat","Backward Compatibility");
        checks.put("actuator_exposure","Actuator Exposure");
        checks.put("swagger_exposure","Swagger");
        checks.put("interceptors_filters","Interceptors");
        checks.put("memory_leaks","Memory Leaks");
        checks.put("dto_entity_mapping","DTO");
        checks.put("response_standard","Response Standard");
        checks.put("scan_dependency_vulnerabilities","Dependency");
        checks.put("scan_license_compliance","License");
        checks.put("code_quality","Code Quality");
        checks.put("circuit_breaker","Circuit Breaker");
        checks.put("distributed_tracing","Distributed Tracing");
        checks.put("multi_tenancy","Multi-Tenancy");
        checks.put("thread_pools","Thread Pool");
        for (var e : checks.entrySet()) {
            String check = e.getKey();
            Map<String, Object> args = new HashMap<>();
            args.put("backendRoot", p.toString());
            args.put("checks", List.of(check));
            args.put("outputFormat", "summary");
            args.put("parallel", false);
            args.put("multi_module", false);
            String out = call(cb, args);
            assertNotNull(out);
            assertTrue(out.contains(e.getValue()) || out.toLowerCase().contains("report") || out.toLowerCase().contains("analysis"), check + ": " + out);
            assertFalse(out.contains("ERROR: Unknown check"), check + ": " + out);
            assertFalse(out.contains("ERROR running "), check + " should not fail: " + out);
            assertFalse(out.contains("ERROR: null"), check + " should not return null error: " + out);
        }
    }

    @Test
    void allChecksAndUnknown() throws Exception {
        Path p = project();
        ToolCallback cb = new QualityAnalyzerConsolidatedConfig().analyzeQuality();
        String all = call(cb, Map.of("backendRoot", p.toString(), "checks", List.of("all"), "multi_module", false));
        assertNotNull(all);
        assertTrue(all.contains("Configuration Properties"));
        assertTrue(all.contains("Thread Pool") || all.contains("Thread Pools"));
        String unknown = call(cb, Map.of("backendRoot", p.toString(), "checks", List.of("nope"), "multi_module", false));
        assertTrue(unknown.contains("Unknown check") || unknown.contains("ERROR"));
    }

    @Test
    void helperMethodsCovered() throws Exception {
        QualityAnalyzerConsolidatedConfig cfg = new QualityAnalyzerConsolidatedConfig();
        var run = QualityAnalyzerConsolidatedConfig.class.getDeclaredMethod("runAnalyzer", java.util.function.Supplier.class, String.class);
        run.setAccessible(true);
        Object ok = run.invoke(cfg, (java.util.function.Supplier<Object>) () -> new Object() { public String toSummary(){ return "SUM"; } }, "X");
        assertEquals("SUM", ok);
        Object err = run.invoke(cfg, (java.util.function.Supplier<Object>) () -> { throw new RuntimeException("boom"); }, "X");
        assertTrue(String.valueOf(err).contains("ERROR running X"));

        var toJson = QualityAnalyzerConsolidatedConfig.class.getDeclaredMethod("toJson", Object.class);
        toJson.setAccessible(true);
        Object json = toJson.invoke(cfg, Map.of("a", 1));
        assertTrue(String.valueOf(json).contains("\"a\""));
        Object bad = toJson.invoke(cfg, new Object() { public String getX(){ throw new RuntimeException("bad"); } });
        assertTrue(String.valueOf(bad).contains("error"));
    }
}
