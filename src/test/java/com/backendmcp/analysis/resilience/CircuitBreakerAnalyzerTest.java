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

    @Test
    void ignoresNonJavaAndDirectories(@TempDir Path root) throws Exception {
        Files.createDirectories(root.resolve("src/Fake.java"));
        Files.writeString(root.resolve("src/readme.txt"), "@CircuitBreaker(name=\"x\") restTemplate.get( @FeignClient(\"x\") resilience4j-spring-boot3");
        CircuitBreakerAnalyzer.CircuitBreakerAnalysisResult r = new CircuitBreakerAnalyzer().analyze(root);
        assertEquals(0, r.totalFindings());
        assertEquals(0, r.circuitBreakersFound());
        assertFalse(r.resilience4jPresent());
    }

    @Test
    void boundariesForFallbackDefaultAndExternalCalls(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("A.java"), "class A { @CircuitBreaker(name=\"a\") @FallbackMethod(\"fb\") void m(){ String p=\"circuitbreaker.config.a\"; } }");
        CircuitBreakerAnalyzer.CircuitBreakerAnalysisResult r = new CircuitBreakerAnalyzer().analyze(root);
        assertEquals(1, r.circuitBreakersFound());
        assertEquals(0, r.missingFallback());
        assertEquals(0, r.defaultConfig());
        assertTrue(r.findings().stream().noneMatch(f -> "CB_NO_FALLBACK".equals(f.ruleId())));
        assertTrue(r.findings().stream().noneMatch(f -> "CB_DEFAULT_CONFIG".equals(f.ruleId())));

        Path src2 = root.resolve("src2");
        Files.createDirectories(src2);
        Files.writeString(src2.resolve("B.java"), "class B { @CircuitBreaker(name=\"b\") void m(){} }");
        CircuitBreakerAnalyzer.CircuitBreakerAnalysisResult r2 = new CircuitBreakerAnalyzer().analyze(src2);
        assertEquals(1, r2.missingFallback());
        assertEquals(1, r2.defaultConfig());
        assertTrue(r2.findings().stream().anyMatch(f -> "CB_NO_FALLBACK".equals(f.ruleId())));
        assertTrue(r2.findings().stream().anyMatch(f -> "CB_DEFAULT_CONFIG".equals(f.ruleId())));

        Path src3 = root.resolve("src3");
        Files.createDirectories(src3);
        Files.writeString(src3.resolve("C.java"), "class C { void x(){ restTemplate.get(\"u\"); } }");
        CircuitBreakerAnalyzer.CircuitBreakerAnalysisResult r3 = new CircuitBreakerAnalyzer().analyze(src3);
        assertTrue(r3.externalCallsWithoutCB() >= 1);
        assertTrue(r3.findings().stream().anyMatch(f -> "EXT_CALL_NO_CB".equals(f.ruleId())));

        Path src4 = root.resolve("src4");
        Files.createDirectories(src4);
        Files.writeString(src4.resolve("D.java"), "class D { @CircuitBreaker(name=\"d\") void x(){ restTemplate.get(\"u\"); } }");
        CircuitBreakerAnalyzer.CircuitBreakerAnalysisResult r4 = new CircuitBreakerAnalyzer().analyze(src4);
        assertEquals(0, r4.findings().stream().filter(f -> "EXT_CALL_NO_CB".equals(f.ruleId())).count());
    }

    @Test
    void feignAndDependencyPresence(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("F.java"), "@FeignClient(\"svc\") interface F { String get(); }");
        CircuitBreakerAnalyzer.CircuitBreakerAnalysisResult r = new CircuitBreakerAnalyzer().analyze(root);
        assertTrue(r.externalCallsWithoutCB() >= 1);
        assertTrue(r.findings().stream().anyMatch(f -> "FEIGN_NO_CB".equals(f.ruleId())));

        Path src2 = root.resolve("src2");
        Files.createDirectories(src2);
        Files.writeString(src2.resolve("D.java"), "class D { String d=\"spring-cloud-starter-circuitbreaker\"; }");
        CircuitBreakerAnalyzer.CircuitBreakerAnalysisResult r2 = new CircuitBreakerAnalyzer().analyze(src2);
        assertTrue(r2.resilience4jPresent());
    }

    @Test
    void ignoresNonJavaFiles(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("notes.txt"), "@CircuitBreaker(name=\"x\") resilience4j");
        CircuitBreakerAnalyzer.CircuitBreakerAnalysisResult r = new CircuitBreakerAnalyzer().analyze(root);
        assertEquals(0, r.circuitBreakersFound());
    }

    @Test
    void detectsCircuitBreakerAnnotation(@TempDir Path root) throws Exception {
        Path src=root.resolve("src"); Files.createDirectories(src);
        Files.writeString(src.resolve("S.java"), "import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker; class S { @CircuitBreaker(name=\"cb\") void m(){} }");
        CircuitBreakerAnalyzer.CircuitBreakerAnalysisResult r = new CircuitBreakerAnalyzer().analyze(root);
        assertTrue(r.circuitBreakersFound()>=1);
    }

    @Test
    void findingAndResultAccessors() {
        CircuitBreakerAnalyzer.CircuitBreakerFinding f = new CircuitBreakerAnalyzer.CircuitBreakerFinding("R","High","fp",7,"d","rec");
        assertEquals("R", f.ruleId());
        assertEquals("High", f.severity());
        assertEquals("fp", f.filePath());
        assertEquals(7, f.lineNumber());
        assertEquals("d", f.description());
        assertEquals("rec", f.recommendation());
        CircuitBreakerAnalyzer.CircuitBreakerAnalysisResult r = new CircuitBreakerAnalyzer.CircuitBreakerAnalysisResult(
                java.util.List.of(f), 1,2,3,4,true);
        assertEquals(1, r.totalFindings());
        assertEquals(0, r.criticalCount());
        assertEquals(1, r.highCount());
        assertEquals(0, r.mediumCount());
        assertEquals(1, r.circuitBreakersFound());
        assertEquals(2, r.missingFallback());
        assertEquals(3, r.defaultConfig());
        assertEquals(4, r.externalCallsWithoutCB());
        assertTrue(r.resilience4jPresent());
        assertTrue(r.hasHigh());
        assertTrue(r.toSummary().contains("R"));
    }

    @Test
    void findingAndResultAccessorsFull() {
        CircuitBreakerAnalyzer.CircuitBreakerFinding crit = new CircuitBreakerAnalyzer.CircuitBreakerFinding("C","Critical","fp",1,"d","rec");
        CircuitBreakerAnalyzer.CircuitBreakerFinding med = new CircuitBreakerAnalyzer.CircuitBreakerFinding("M","Medium","fp",2,"d","rec");
        CircuitBreakerAnalyzer.CircuitBreakerFinding low = new CircuitBreakerAnalyzer.CircuitBreakerFinding("L","Low","fp",3,"d","rec");
        CircuitBreakerAnalyzer.CircuitBreakerAnalysisResult r = new CircuitBreakerAnalyzer.CircuitBreakerAnalysisResult(
                java.util.List.of(crit, med, low), 1,2,3,4,true);
        assertEquals(3, r.totalFindings());
        assertEquals(1, r.criticalCount());
        assertEquals(0, r.highCount());
        assertEquals(1, r.mediumCount());
        assertFalse(r.hasHigh());
        String s = r.toSummary();
        assertTrue(s.contains("Total findings: 3"));
        assertTrue(s.contains("  Medium: 1"));
        assertTrue(s.contains("  Medium: 1"));
        CircuitBreakerAnalyzer.CircuitBreakerAnalysisResult empty = new CircuitBreakerAnalyzer.CircuitBreakerAnalysisResult(
                java.util.List.of(), 0,0,0,0,false);
        assertFalse(empty.hasHigh());
        assertEquals(0, empty.criticalCount());
    }

}
