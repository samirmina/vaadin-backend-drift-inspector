package com.backendmcp.analysis.tracing;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class DistributedTracingAnalyzerTest {

    @Test
    void analyzeDetectsMissingTracingConcerns(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Client.java"), """
                package com.example;
                import org.springframework.web.client.RestTemplate;
                public class Client {
                    RestTemplate restTemplate = new RestTemplate();
                    public void call(){ restTemplate.getForObject("http://x", String.class); }
                }
                """);

        DistributedTracingAnalyzer analyzer = new DistributedTracingAnalyzer();
        DistributedTracingAnalyzer.DistributedTracingAnalysisResult result = analyzer.analyze(root);

        assertNotNull(result);
        assertFalse(result.otelPresent());
        assertTrue(result.missingTraceId() >= 1);
        assertTrue(result.missingBaggage() >= 1);
        assertTrue(result.missingSampling() >= 1);
        assertTrue(result.missingExporter() >= 1);
        assertNotNull(result.toSummary());
        assertTrue(result.totalFindings() >= 0);
    }

    @Test
    void analyzeWithTracingInstrumentation(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("TracedClient.java"), """
                package com.example;
                import io.opentelemetry.api.trace.Span;
                import org.springframework.web.client.RestTemplate;
                public class TracedClient {
                    // opentelemetry-spring-boot-starter
                    String traceId = "X-B3-TraceId";
                    String baggage = "baggage";
                    String sampling = "trace.sampling.probability";
                    String exporter = "otlp exporter zipkin";
                    RestTemplate restTemplate = new RestTemplate();
                    @io.opentelemetry.instrumentation.annotations.WithSpan
                    public void call(){ restTemplate.getForObject("http://x", String.class); }
                }
                """);

        DistributedTracingAnalyzer analyzer = new DistributedTracingAnalyzer();
        DistributedTracingAnalyzer.DistributedTracingAnalysisResult result = analyzer.analyze(root);

        assertTrue(result.otelPresent());
        assertTrue(result.spansFound() >= 0);
        assertNotNull(result.toSummary());
    }

    @Test
    void emptyProjectNoFindings(@TempDir Path root) {
        DistributedTracingAnalyzer.DistributedTracingAnalysisResult r = new DistributedTracingAnalyzer().analyze(root);
        assertEquals(0, r.spansFound());
        assertEquals(0, r.servicesWithoutTracing());
        assertEquals(0, r.missingTraceId());
        assertEquals(0, r.missingBaggage());
        assertEquals(0, r.missingSampling());
        assertEquals(0, r.missingExporter());
        assertFalse(r.otelPresent());
        assertEquals(0, r.totalFindings());
        assertFalse(r.hasMedium());
    }

    @Test
    void ignoresNonJavaAndDirectories(@TempDir Path root) throws Exception {
        Files.createDirectories(root.resolve("src/Fake.java"));
        Files.writeString(root.resolve("src/readme.txt"), "@WithSpan opentelemetry-spring traceId baggage sampling zipkin restTemplate.get(");
        Files.writeString(root.resolve("src/script.js"), "@Span class X{}");
        DistributedTracingAnalyzer.DistributedTracingAnalysisResult r = new DistributedTracingAnalyzer().analyze(root);
        assertEquals(0, r.spansFound());
        assertEquals(0, r.totalFindings());
        assertFalse(r.otelPresent());
    }

    @Test
    void missingFlagsAndRestSpanBoundary(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("C.java"), "class C { void x(){ restTemplate.get(\"u\"); } }");
        DistributedTracingAnalyzer.DistributedTracingAnalysisResult r = new DistributedTracingAnalyzer().analyze(root);
        assertEquals(1, r.missingTraceId());
        assertEquals(1, r.missingBaggage());
        assertEquals(1, r.missingSampling());
        assertEquals(1, r.missingExporter());
        assertTrue(r.servicesWithoutTracing() >= 1);
        assertTrue(r.findings().stream().anyMatch(f -> "TRACE_ID_MISSING".equals(f.ruleId())));
        assertTrue(r.findings().stream().anyMatch(f -> "BAGGAGE_MISSING".equals(f.ruleId())));
        assertTrue(r.findings().stream().anyMatch(f -> "SAMPLING_NOT_CONFIGURED".equals(f.ruleId())));
        assertTrue(r.findings().stream().anyMatch(f -> "EXPORTER_NOT_CONFIGURED".equals(f.ruleId())));
        assertTrue(r.findings().stream().anyMatch(f -> "REST_CALL_NO_SPAN".equals(f.ruleId())));

        Path src2 = root.resolve("src2");
        Files.createDirectories(src2);
        Files.writeString(src2.resolve("C.java"), "class C { String traceId; String baggage; String sampling; String zipkin; @WithSpan void x(){ restTemplate.get(\"u\"); } }");
        DistributedTracingAnalyzer.DistributedTracingAnalysisResult r2 = new DistributedTracingAnalyzer().analyze(src2);
        assertEquals(0, r2.missingTraceId());
        assertEquals(0, r2.missingBaggage());
        assertEquals(0, r2.missingSampling());
        assertEquals(0, r2.missingExporter());
        assertEquals(0, r2.servicesWithoutTracing());
        assertTrue(r2.spansFound() >= 1);
    }

    @Test
    void otelPresentDetection(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("P.java"), "class P { String d=\"spring-cloud-starter-sleuth\"; String traceId; String baggage; String sampling; String zipkin; }");
        DistributedTracingAnalyzer.DistributedTracingAnalysisResult r = new DistributedTracingAnalyzer().analyze(root);
        assertTrue(r.otelPresent());
        assertEquals(0, r.totalFindings());
    }

    @Test
    void findingAndResultAccessors() {
        DistributedTracingAnalyzer.TracingFinding f = new DistributedTracingAnalyzer.TracingFinding("R","Medium","fp",7,"d","rec");
        assertEquals("R", f.ruleId());
        assertEquals("Medium", f.severity());
        assertEquals("fp", f.filePath());
        assertEquals(7, f.lineNumber());
        assertEquals("d", f.description());
        assertEquals("rec", f.recommendation());
        DistributedTracingAnalyzer.DistributedTracingAnalysisResult r = new DistributedTracingAnalyzer.DistributedTracingAnalysisResult(
                java.util.List.of(f), 1,2,3,4,5,6,true);
        assertEquals(1, r.totalFindings());
        assertEquals(0, r.criticalCount());
        assertEquals(0, r.highCount());
        assertEquals(1, r.mediumCount());
        assertEquals(1, r.spansFound());
        assertEquals(2, r.servicesWithoutTracing());
        assertEquals(3, r.missingTraceId());
        assertEquals(4, r.missingBaggage());
        assertEquals(5, r.missingSampling());
        assertEquals(6, r.missingExporter());
        assertTrue(r.otelPresent());
        assertTrue(r.hasMedium());
        assertTrue(r.toSummary().contains("R"));
    }

    @Test
    void findingAndResultAccessorsFull() {
        DistributedTracingAnalyzer.TracingFinding crit = new DistributedTracingAnalyzer.TracingFinding("C","Critical","fp",1,"d","rec");
        DistributedTracingAnalyzer.TracingFinding high = new DistributedTracingAnalyzer.TracingFinding("H","High","fp",2,"d","rec");
        DistributedTracingAnalyzer.TracingFinding low = new DistributedTracingAnalyzer.TracingFinding("L","Low","fp",3,"d","rec");
        DistributedTracingAnalyzer.DistributedTracingAnalysisResult r = new DistributedTracingAnalyzer.DistributedTracingAnalysisResult(
                java.util.List.of(crit, high, low), 1,2,3,4,5,6,true);
        assertEquals(3, r.totalFindings());
        assertEquals(1, r.criticalCount());
        assertEquals(1, r.highCount());
        assertEquals(0, r.mediumCount());
        assertEquals(1, r.lowCount());
        assertFalse(r.hasMedium());
        String s = r.toSummary();
        assertTrue(s.contains("Total findings: 3"));
        assertTrue(s.contains("  Medium: 0"));
        assertTrue(s.contains("  Low: 1"));
        assertTrue(s.contains("[Critical] C"));
        assertTrue(s.contains("[High] H"));
        DistributedTracingAnalyzer.DistributedTracingAnalysisResult empty = new DistributedTracingAnalyzer.DistributedTracingAnalysisResult(
                java.util.List.of(), 0,0,0,0,0,0,false);
        assertFalse(empty.hasMedium());
        assertEquals(0, empty.criticalCount());
        assertEquals(0, empty.highCount());
        assertEquals(0, empty.lowCount());
    }

}
