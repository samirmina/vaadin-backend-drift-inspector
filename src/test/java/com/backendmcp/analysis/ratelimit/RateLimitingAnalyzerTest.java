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
        assertEquals(1, result.restTemplateCount());
        assertEquals(1, result.webClientCount());
        assertEquals(1, result.controllerCount());
        assertEquals(1, result.controllersWithoutProtectionCount());
        assertFalse(result.hasResilience4jDep());
        assertFalse(result.hasBucket4jDep());
        assertFalse(result.hasResilienceConfig());
        assertEquals(0, result.resilience4jClassCount());
        assertEquals(2, result.totalFindings());
        assertEquals(0, result.criticalCount());
        assertEquals(1, result.highCount());
        assertEquals(1, result.mediumCount());
        assertEquals(0, result.lowCount());
        assertFalse(result.hasCritical());
        assertTrue(result.hasHigh());
        assertTrue(result.findings().stream().anyMatch(f -> "HTTP_CLIENT_WITHOUT_RESILIENCE".equals(f.ruleId()) && "High".equals(f.severity()) && f.description().contains("2 class(es)")));
        assertTrue(result.findings().stream().anyMatch(f -> "CONTROLLERS_WITHOUT_RATE_LIMITING".equals(f.ruleId()) && "Medium".equals(f.severity()) && f.description().contains("All 1 controller(s)")));
        String summary = result.toSummary();
        assertTrue(summary.contains("RestTemplate classes: 1"));
        assertTrue(summary.contains("WebClient classes: 1"));
        assertTrue(summary.contains("Controllers: 1"));
        assertTrue(summary.contains("Controllers without protection: 1"));
        assertTrue(summary.contains("Total findings: 2"));
        assertTrue(summary.contains("  High: 1"));
        assertTrue(summary.contains("  Medium: 1"));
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
        assertEquals(0, result.controllersWithoutProtectionCount());
        assertTrue(result.findings().stream().noneMatch(f -> "HTTP_CLIENT_WITHOUT_RESILIENCE".equals(f.ruleId())));
        assertTrue(result.findings().stream().noneMatch(f -> "CONTROLLERS_WITHOUT_RATE_LIMITING".equals(f.ruleId())));
        assertTrue(result.findings().stream().noneMatch(f -> "MISSING_RESILIENCE_CONFIG".equals(f.ruleId())));
        assertNotNull(result.toSummary());
    }

    @Test
    void analyzeNoJavaNoControllersNoHttpClients(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("notes.txt"), "ignore");
        Files.createDirectories(src.resolve("dir.java"));
        Files.writeString(root.resolve("pom.xml"), "<project></project>");
        Files.writeString(root.resolve("application.properties"), "server.port=8080");
        RateLimitingAnalyzer analyzer = new RateLimitingAnalyzer();
        RateLimitingAnalyzer.RateLimitingAnalysisResult result = analyzer.analyze(root);
        assertEquals(0, result.restTemplateCount());
        assertEquals(0, result.webClientCount());
        assertEquals(0, result.controllerCount());
        assertEquals(0, result.controllersWithoutProtectionCount());
        assertEquals(0, result.resilience4jClassCount());
        assertFalse(result.hasResilience4jDep());
        assertFalse(result.hasBucket4jDep());
        assertFalse(result.hasResilienceConfig());
        assertTrue(result.findings().isEmpty());
    }

    @Test
    void analyzeHttpClientsWithoutResilienceAndAllControllersUnprotected(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Client.java"), """
                package com.example;
                import org.springframework.web.client.RestTemplate;
                public class Client { RestTemplate rt; }
                """);
        Files.writeString(src.resolve("ApiController.java"), """
                package com.example;
                import org.springframework.web.bind.annotation.*;
                @RestController
                public class ApiController {
                    @GetMapping("/x") public String x(){ return "x"; }
                }
                """);
        Files.writeString(src.resolve("Api2Controller.java"), """
                package com.example;
                import org.springframework.web.bind.annotation.*;
                @RestController
                public class Api2Controller {
                    @PostMapping("/y") public String y(){ return "y"; }
                }
                """);
        RateLimitingAnalyzer analyzer = new RateLimitingAnalyzer();
        RateLimitingAnalyzer.RateLimitingAnalysisResult result = analyzer.analyze(root);
        assertEquals(1, result.restTemplateCount());
        assertEquals(0, result.webClientCount());
        assertEquals(2, result.controllerCount());
        assertEquals(2, result.controllersWithoutProtectionCount());
        assertTrue(result.findings().stream().anyMatch(f -> "HTTP_CLIENT_WITHOUT_RESILIENCE".equals(f.ruleId()) && "High".equals(f.severity()) && f.description().contains("1 class(es)")));
        assertTrue(result.findings().stream().anyMatch(f -> "CONTROLLERS_WITHOUT_RATE_LIMITING".equals(f.ruleId()) && "Medium".equals(f.severity()) && f.description().contains("All 2 controller(s)")));
    }

    @Test
    void analyzeResilienceAnnotationsWithoutDependency(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("ProtectedController.java"), """
                package com.example;
                import org.springframework.web.bind.annotation.*;
                import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
                @RestController
                public class ProtectedController {
                    @GetMapping("/p")
                    @RateLimiter(name="api")
                    public String p(){ return "ok"; }
                }
                """);
        Files.writeString(root.resolve("pom.xml"), "<project></project>");
        RateLimitingAnalyzer analyzer = new RateLimitingAnalyzer();
        RateLimitingAnalyzer.RateLimitingAnalysisResult result = analyzer.analyze(root);
        assertTrue(result.resilience4jClassCount() >= 1);
        assertFalse(result.hasResilience4jDep());
        assertFalse(result.hasBucket4jDep());
        assertTrue(result.findings().stream().anyMatch(f -> "RESILIENCE_ANNOTATIONS_WITHOUT_DEPENDENCY".equals(f.ruleId()) && "High".equals(f.severity())));
        assertTrue(result.findings().stream().noneMatch(f -> "CONTROLLERS_WITHOUT_RATE_LIMITING".equals(f.ruleId())));
    }

    @Test
    void analyzeResilienceDepWithoutConfig(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("pom.xml"), """
                <project><dependencies>
                  <dependency><artifactId>resilience4j-spring-boot3</artifactId></dependency>
                </dependencies></project>
                """);
        Files.writeString(root.resolve("application.properties"), "server.port=8080");
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Plain.java"), "package com.example; public class Plain {}");
        RateLimitingAnalyzer analyzer = new RateLimitingAnalyzer();
        RateLimitingAnalyzer.RateLimitingAnalysisResult result = analyzer.analyze(root);
        assertTrue(result.hasResilience4jDep());
        assertFalse(result.hasResilienceConfig());
        assertTrue(result.findings().stream().anyMatch(f -> "MISSING_RESILIENCE_CONFIG".equals(f.ruleId()) && "Low".equals(f.severity())));
    }

    @Test
    void analyzeBucket4jDepSuppressesHttpClientFinding(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("build.gradle"), """
                dependencies { implementation 'com.bucket4j:bucket4j-core:8.0.1' }
                """);
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Client.java"), """
                package com.example;
                import org.springframework.web.reactive.function.client.WebClient;
                public class Client { WebClient wc; }
                """);
        RateLimitingAnalyzer analyzer = new RateLimitingAnalyzer();
        RateLimitingAnalyzer.RateLimitingAnalysisResult result = analyzer.analyze(root);
        assertTrue(result.hasBucket4jDep());
        assertEquals(1, result.webClientCount());
        assertTrue(result.findings().stream().noneMatch(f -> "HTTP_CLIENT_WITHOUT_RESILIENCE".equals(f.ruleId())));
    }

    @Test
    void nonBuildNonConfigIgnored(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("README.md"), "resilience4j bucket4j");
        RateLimitingAnalyzer.RateLimitingAnalysisResult r = new RateLimitingAnalyzer().analyze(root);
        assertFalse(r.hasResilience4jDep());
        assertFalse(r.hasBucket4jDep());
    }

    @Test
    void configFileWithoutResiliencePattern(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("application.properties"), "server.port=8080\n");
        RateLimitingAnalyzer.RateLimitingAnalysisResult r = new RateLimitingAnalyzer().analyze(root);
        assertFalse(r.hasResilienceConfig());
    }

    @Test
    void findingAccessors() {
        RateLimitingAnalyzer.RateLimitingFinding f = new RateLimitingAnalyzer.RateLimitingFinding("R","High","fp","d","rec");
        assertEquals("R", f.ruleId());
        assertEquals("High", f.severity());
        assertEquals("fp", f.filePath());
        assertEquals("d", f.description());
        assertEquals("rec", f.recommendation());
    }

}
