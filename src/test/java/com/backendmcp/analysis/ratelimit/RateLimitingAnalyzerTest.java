package com.backendmcp.analysis.ratelimit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class RateLimitingAnalyzerTest {

    @Test
    void analyzeHttpClientsAndControllersWithoutResilience(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Client.java"), """
                package com.example;
                import org.springframework.stereotype.Service;
                import org.springframework.web.client.RestTemplate;
                import org.springframework.web.reactive.function.client.WebClient;
                @Service
                public class Client {
                    RestTemplate restTemplate;
                    WebClient webClient;
                    public void call() {}
                }
                """);
        Files.writeString(src.resolve("ApiController.java"), """
                package com.example;
                import org.springframework.web.bind.annotation.*;
                @RestController
                public class ApiController {
                    @GetMapping("/x") public String x(){ return "x"; }
                }
                """);

        RateLimitingAnalyzer analyzer = new RateLimitingAnalyzer();
        RateLimitingAnalyzer.RateLimitingAnalysisResult result = analyzer.analyze(root);

        assertNotNull(result);
        assertTrue(result.restTemplateCount() >= 1);
        assertTrue(result.webClientCount() >= 1);
        assertTrue(result.controllerCount() >= 1);
        assertTrue(result.controllersWithoutProtectionCount() >= 1);
        assertFalse(result.hasResilience4jDep());
        assertNotNull(result.toSummary());
        assertTrue(result.totalFindings() >= 0);
    }

    @Test
    void analyzeWithResilienceAnnotationsAndDeps(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("pom.xml"), """
                <project><dependencies>
                  <dependency><groupId>io.github.resilience4j</groupId><artifactId>resilience4j-spring-boot3</artifactId></dependency>
                </dependencies></project>
                """);
        Files.writeString(root.resolve("application.yml"), """
                resilience4j.circuitbreaker:
                  instances:
                    api:
                      slidingWindowSize: 10
                resilience4j.ratelimiter:
                  instances:
                    api:
                      limitForPeriod: 10
                """);
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("ProtectedController.java"), """
                package com.example;
                import org.springframework.web.bind.annotation.*;
                import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
                import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
                @RestController
                public class ProtectedController {
                    @GetMapping("/p")
                    @CircuitBreaker(name="api")
                    @RateLimiter(name="api")
                    public String p(){ return "ok"; }
                }
                """);
        Files.writeString(src.resolve("Client.java"), """
                package com.example;
                import org.springframework.web.client.RestTemplate;
                public class Client { RestTemplate rt; }
                """);

        RateLimitingAnalyzer analyzer = new RateLimitingAnalyzer();
        RateLimitingAnalyzer.RateLimitingAnalysisResult result = analyzer.analyze(root);

        assertTrue(result.hasResilience4jDep());
        assertTrue(result.hasResilienceConfig());
        assertTrue(result.resilience4jClassCount() >= 1);
        assertNotNull(result.toSummary());
    }
}
