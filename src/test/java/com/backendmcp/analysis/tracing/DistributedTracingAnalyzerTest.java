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
}
