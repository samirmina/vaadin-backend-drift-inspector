package com.backendmcp.analysis.retry;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class RetryTimeoutAnalyzerTest {

    @Test
    void analyzeHttpClientsWithoutTimeoutAndCbWithoutRetry(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Client.java"), """
                package com.example;
                import org.springframework.web.client.RestTemplate;
                import org.springframework.web.reactive.function.client.WebClient;
                public class Client {
                    RestTemplate restTemplate;
                    WebClient webClient;
                }
                """);
        Files.writeString(src.resolve("Api.java"), """
                package com.example;
                import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
                public class Api {
                    @CircuitBreaker(name="x")
                    public void call(){}
                }
                """);

        RetryTimeoutAnalyzer analyzer = new RetryTimeoutAnalyzer();
        RetryTimeoutAnalyzer.RetryTimeoutAnalysisResult result = analyzer.analyze(root);

        assertNotNull(result);
        assertTrue(result.restTemplateCount() >= 1);
        assertTrue(result.webClientCount() >= 1);
        assertTrue(result.circuitBreakerCount() >= 1);
        assertEquals(0, result.timeoutCount());
        assertNotNull(result.toSummary());
        assertTrue(result.totalFindings() >= 0);
    }

    @Test
    void analyzeWithRetryTimeoutAndBackoff(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("ResilientClient.java"), """
                package com.example;
                import org.springframework.retry.annotation.Retryable;
                import org.springframework.retry.annotation.Backoff;
                import org.springframework.web.client.RestTemplate;
                public class ResilientClient {
                    RestTemplate restTemplate;
                    void init(){
                        restTemplate.setConnectTimeout(1000);
                        restTemplate.setReadTimeout(1000);
                    }
                    @Retryable(maxAttempts = 3, backoff = @Backoff(delay = 100))
                    public void call(){}
                }
                """);

        RetryTimeoutAnalyzer analyzer = new RetryTimeoutAnalyzer();
        RetryTimeoutAnalyzer.RetryTimeoutAnalysisResult result = analyzer.analyze(root);

        assertTrue(result.retryableCount() >= 1);
        assertTrue(result.timeoutCount() >= 1);
        assertTrue(result.hasBackoffConfig());
        assertTrue(result.hasMaxAttemptsConfig());
        assertNotNull(result.toSummary());
    }
}
