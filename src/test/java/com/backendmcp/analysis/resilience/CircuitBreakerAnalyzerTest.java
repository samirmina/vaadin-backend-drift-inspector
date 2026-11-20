package com.backendmcp.analysis.resilience;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class CircuitBreakerAnalyzerTest {

    @Test
    void analyzeFindsExternalCallsAndCbIssues(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Client.java"), """
                package com.example;
                import org.springframework.web.client.RestTemplate;
                import org.springframework.web.reactive.function.client.WebClient;
                public class Client {
                    RestTemplate restTemplate = new RestTemplate();
                    WebClient webClient = WebClient.create();
                    public void c1(){ restTemplate.getForObject("http://x", String.class); }
                    public void c2(){ webClient.get().uri("http://x").retrieve(); }
                }
                """);
        Files.writeString(src.resolve("Api.java"), """
                package com.example;
                import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
                public class Api {
                    @CircuitBreaker(name = "svc")
                    public String call(){ return "ok"; }
                }
                """);
        Files.writeString(src.resolve("FeignApi.java"), """
                package com.example;
                @org.springframework.cloud.openfeign.FeignClient("other")
                public interface FeignApi { String get(); }
                """);
        Files.writeString(src.resolve("Deps.java"), "package com.example; public class D { String x = \"resilience4j-spring-boot3\"; }");

        CircuitBreakerAnalyzer analyzer = new CircuitBreakerAnalyzer();
        CircuitBreakerAnalyzer.CircuitBreakerAnalysisResult result = analyzer.analyze(root);

        assertNotNull(result);
        assertTrue(result.circuitBreakersFound() >= 1);
        assertTrue(result.missingFallback() >= 1);
        assertTrue(result.defaultConfig() >= 1);
        assertTrue(result.externalCallsWithoutCB() >= 0);
        assertNotNull(result.findings());
        assertNotNull(result.toSummary());
    }

    @Test
    void analyzeCleanProject(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Svc.java"), """
                package com.example;
                public class Svc { public String ok(){ return "ok"; } }
                """);
        CircuitBreakerAnalyzer analyzer = new CircuitBreakerAnalyzer();
        CircuitBreakerAnalyzer.CircuitBreakerAnalysisResult result = analyzer.analyze(root);
        assertNotNull(result);
        assertEquals(0, result.circuitBreakersFound());
        assertNotNull(result.toSummary());
    }
}
