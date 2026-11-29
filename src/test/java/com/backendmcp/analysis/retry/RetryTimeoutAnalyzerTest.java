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
        Files.writeString(src.resolve("notes.txt"), "RestTemplate WebClient @Retryable");

        RetryTimeoutAnalyzer.RetryTimeoutAnalysisResult result = new RetryTimeoutAnalyzer().analyze(root);

        assertEquals(1, result.restTemplateCount());
        assertEquals(1, result.webClientCount());
        assertEquals(1, result.circuitBreakerCount());
        assertEquals(0, result.retryableCount());
        assertEquals(0, result.timeoutCount());
        assertFalse(result.hasBackoffConfig());
        assertFalse(result.hasMaxAttemptsConfig());
        assertEquals(2, result.totalFindings());
        assertEquals(0, result.criticalCount());
        assertEquals(1, result.highCount());
        assertEquals(1, result.mediumCount());
        assertEquals(0, result.lowCount());
        assertFalse(result.hasCritical());
        assertTrue(result.hasHigh());

        RetryTimeoutAnalyzer.RetryTimeoutFinding http = result.findings().stream()
                .filter(f -> "HTTP_CLIENT_WITHOUT_TIMEOUT".equals(f.ruleId())).findFirst().orElseThrow();
        assertEquals("High", http.severity());
        assertEquals(root.toString(), http.filePath());
        assertEquals("2 class(es) use RestTemplate/WebClient without timeout settings", http.description());
        assertEquals("Set connect and read timeouts to prevent hanging requests", http.recommendation());

        RetryTimeoutAnalyzer.RetryTimeoutFinding cb = result.findings().stream()
                .filter(f -> "CIRCUIT_BREAKER_WITHOUT_RETRY".equals(f.ruleId())).findFirst().orElseThrow();
        assertEquals("Medium", cb.severity());
        assertEquals("Circuit breaker used without @Retryable for transient failure recovery", cb.description());
        assertEquals("Add @Retryable with backoff for transient error handling", cb.recommendation());

        String summary = result.toSummary();
        assertTrue(summary.contains("=== Retry/Timeout Analysis Report ==="));
        assertTrue(summary.contains("RestTemplate classes: 1"));
        assertTrue(summary.contains("WebClient classes: 1"));
        assertTrue(summary.contains("@Retryable classes: 0"));
        assertTrue(summary.contains("Classes with timeout: 0"));
        assertTrue(summary.contains("Circuit breaker classes: 1"));
        assertTrue(summary.contains("Has backoff config: false"));
        assertTrue(summary.contains("Has max attempts config: false"));
        assertTrue(summary.contains("Total findings: 2"));
        assertTrue(summary.contains("[High] HTTP_CLIENT_WITHOUT_TIMEOUT"));
        assertTrue(summary.contains("[Medium] CIRCUIT_BREAKER_WITHOUT_RETRY"));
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

        RetryTimeoutAnalyzer.RetryTimeoutAnalysisResult result = new RetryTimeoutAnalyzer().analyze(root);

        assertEquals(1, result.restTemplateCount());
        assertEquals(0, result.webClientCount());
        assertEquals(1, result.retryableCount());
        assertEquals(1, result.timeoutCount());
        assertEquals(0, result.circuitBreakerCount());
        assertTrue(result.hasBackoffConfig());
        assertTrue(result.hasMaxAttemptsConfig());
        assertEquals(0, result.totalFindings());
        assertFalse(result.hasHigh());
        assertFalse(result.hasCritical());
        assertEquals(0, result.mediumCount());
        assertEquals(0, result.lowCount());
        String summary = result.toSummary();
        assertTrue(summary.contains("Total findings: 0"));
        assertTrue(summary.contains("Has backoff config: true"));
        assertTrue(summary.contains("Has max attempts config: true"));
    }

    @Test
    void analyzeRetryWithoutBackoffAndMaxAttempts(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("RetryOnly.java"), """
                package com.example;
                import org.springframework.retry.annotation.Retryable;
                public class RetryOnly {
                    @Retryable
                    public void call(){}
                }
                """);

        RetryTimeoutAnalyzer.RetryTimeoutAnalysisResult result = new RetryTimeoutAnalyzer().analyze(root);

        assertEquals(1, result.retryableCount());
        assertFalse(result.hasBackoffConfig());
        assertFalse(result.hasMaxAttemptsConfig());
        assertEquals(2, result.totalFindings());
        assertEquals(2, result.lowCount());
        assertTrue(result.findings().stream().anyMatch(f -> "MISSING_BACKOFF_CONFIG".equals(f.ruleId())
                && "Low".equals(f.severity())
                && "@Retryable used without @Backoff configuration".equals(f.description())
                && "Add @Backoff with delay and multiplier for retry backoff".equals(f.recommendation())));
        assertTrue(result.findings().stream().anyMatch(f -> "MISSING_MAX_ATTEMPTS".equals(f.ruleId())
                && "Low".equals(f.severity())
                && "@Retryable used without maxAttempts configuration".equals(f.description())
                && "Set maxAttempts to limit retry count".equals(f.recommendation())));
    }

    @Test
    void analyzeNoHttpClientsNoFindings(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Plain.java"), """
                package com.example;
                public class Plain { public void ok(){} }
                """);

        RetryTimeoutAnalyzer.RetryTimeoutAnalysisResult result = new RetryTimeoutAnalyzer().analyze(root);

        assertEquals(0, result.restTemplateCount());
        assertEquals(0, result.webClientCount());
        assertEquals(0, result.retryableCount());
        assertEquals(0, result.timeoutCount());
        assertEquals(0, result.circuitBreakerCount());
        assertEquals(0, result.totalFindings());
        assertFalse(result.hasCritical());
        assertFalse(result.hasHigh());
    }

    @Test
    void findingAndResultAccessors() {
        RetryTimeoutAnalyzer.RetryTimeoutFinding f = new RetryTimeoutAnalyzer.RetryTimeoutFinding("R","High","fp","d","rec");
        assertEquals("R", f.ruleId());
        assertEquals("High", f.severity());
        assertEquals("fp", f.filePath());
        assertEquals("d", f.description());
        assertEquals("rec", f.recommendation());
        RetryTimeoutAnalyzer.RetryTimeoutFinding crit = new RetryTimeoutAnalyzer.RetryTimeoutFinding("C","Critical","fp","d","rec");
        RetryTimeoutAnalyzer.RetryTimeoutFinding med = new RetryTimeoutAnalyzer.RetryTimeoutFinding("M","Medium","fp","d","rec");
        RetryTimeoutAnalyzer.RetryTimeoutFinding low = new RetryTimeoutAnalyzer.RetryTimeoutFinding("L","Low","fp","d","rec");
        RetryTimeoutAnalyzer.RetryTimeoutAnalysisResult r = new RetryTimeoutAnalyzer.RetryTimeoutAnalysisResult(
                java.util.List.of(f,crit,med,low),1,2,3,4,5,true,true);
        assertEquals(4, r.totalFindings());
        assertEquals(1, r.criticalCount());
        assertEquals(1, r.highCount());
        assertEquals(1, r.mediumCount());
        assertEquals(1, r.lowCount());
        assertEquals(1, r.restTemplateCount());
        assertEquals(2, r.webClientCount());
        assertEquals(3, r.retryableCount());
        assertEquals(4, r.timeoutCount());
        assertEquals(5, r.circuitBreakerCount());
        assertTrue(r.hasCritical());
        assertTrue(r.hasHigh());
        String s = r.toSummary();
        assertTrue(s.contains("  Critical: 1"));
        assertTrue(s.contains("  High: 1"));
        assertTrue(s.contains("  Medium: 1"));
        assertTrue(s.contains("  Low: 1"));
        RetryTimeoutAnalyzer.RetryTimeoutAnalysisResult empty = new RetryTimeoutAnalyzer.RetryTimeoutAnalysisResult(
                java.util.List.of(),0,0,0,0,0,false,false);
        assertFalse(empty.hasCritical());
        assertFalse(empty.hasHigh());
    }

}
