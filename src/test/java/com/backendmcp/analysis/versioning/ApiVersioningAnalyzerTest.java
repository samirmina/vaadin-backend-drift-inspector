package com.backendmcp.analysis.versioning;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ApiVersioningAnalyzerTest {

    @Test
    void analyzeControllersWithoutVersioning(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("UserController.java"), """
                package com.example;
                import org.springframework.web.bind.annotation.*;
                @RestController
                @RequestMapping("/users")
                public class UserController {
                    @GetMapping public String list(){ return "ok"; }
                }
                """);

        ApiVersioningAnalyzer analyzer = new ApiVersioningAnalyzer();
        ApiVersioningAnalyzer.ApiVersioningAnalysisResult result = analyzer.analyze(root);

        assertNotNull(result);
        assertTrue(result.controllerCount() >= 1);
        assertTrue(result.controllersWithoutVersionCount() >= 1);
        assertFalse(result.hasVersionInPath());
        assertNotNull(result.toSummary());
        assertTrue(result.totalFindings() >= 0);
    }

    @Test
    void analyzeWithPathVersioningAndDeprecated(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("V1Controller.java"), """
                package com.example;
                import org.springframework.web.bind.annotation.*;
                @RestController
                @RequestMapping("/api/v1/users")
                public class V1Controller {
                    @Deprecated
                    @GetMapping public String list(){ return "ok"; }
                }
                """);
        Files.writeString(src.resolve("V2Controller.java"), """
                package com.example;
                import org.springframework.web.bind.annotation.*;
                @RestController
                @RequestMapping("/api/v2/users")
                public class V2Controller {
                    @GetMapping public String list(){ return "ok"; }
                }
                """);

        ApiVersioningAnalyzer analyzer = new ApiVersioningAnalyzer();
        ApiVersioningAnalyzer.ApiVersioningAnalysisResult result = analyzer.analyze(root);

        assertTrue(result.hasVersionInPath());
        assertTrue(result.controllersWithVersionCount() >= 1);
        assertTrue(result.deprecatedEndpointCount() >= 1);
        assertNotNull(result.toSummary());
    }

    @Test
    void analyzeMixedVersioningStrategies(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("MixedController.java"), """
                package com.example;
                import org.springframework.web.bind.annotation.*;
                @RestController
                @RequestMapping("/api/v1/mixed")
                public class MixedController {
                    @GetMapping
                    public String get(@RequestParam String version, @RequestHeader("api-version") String hv){ return "ok"; }
                }
                """);

        ApiVersioningAnalyzer analyzer = new ApiVersioningAnalyzer();
        ApiVersioningAnalyzer.ApiVersioningAnalysisResult result = analyzer.analyze(root);

        assertNotNull(result);
        assertTrue(result.hasVersionInPath() || result.hasVersionParam() || result.hasVersionHeader());
        assertNotNull(result.toSummary());
    }

    @Test
    void emptyProjectNoFindings(@TempDir Path root) {
        ApiVersioningAnalyzer.ApiVersioningAnalysisResult r = new ApiVersioningAnalyzer().analyze(root);
        assertEquals(0, r.controllerCount());
        assertEquals(0, r.controllersWithVersionCount());
        assertEquals(0, r.controllersWithoutVersionCount());
        assertEquals(0, r.deprecatedEndpointCount());
        assertFalse(r.hasVersionInPath());
        assertFalse(r.hasVersionParam());
        assertFalse(r.hasVersionHeader());
        assertFalse(r.mixedStrategies());
        assertEquals(0, r.totalFindings());
        assertTrue(r.toSummary().contains("API Versioning"));
    }

    @Test
    void ignoresNonJavaAndDirectories(@TempDir Path root) throws Exception {
        Files.createDirectories(root.resolve("src/Fake.java"));
        Files.writeString(root.resolve("src/readme.txt"), "@RestController @RequestMapping(\"/v1/x\") @Deprecated api-version @RequestParam version");
        Files.writeString(root.resolve("src/script.js"), "@RestController class X{}");
        ApiVersioningAnalyzer.ApiVersioningAnalysisResult r = new ApiVersioningAnalyzer().analyze(root);
        assertEquals(0, r.controllerCount());
        assertEquals(0, r.totalFindings());
    }

    @Test
    void noApiVersioningBoundary(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("C.java"), "@RestController class C { @GetMapping(\"/x\") void x(){} }");
        ApiVersioningAnalyzer.ApiVersioningAnalysisResult r = new ApiVersioningAnalyzer().analyze(root);
        assertEquals(1, r.controllerCount());
        assertEquals(1, r.controllersWithoutVersionCount());
        assertTrue(r.findings().stream().anyMatch(f -> "NO_API_VERSIONING".equals(f.ruleId()) && "Medium".equals(f.severity())));

        Path src2 = root.resolve("src2");
        Files.createDirectories(src2);
        Files.writeString(src2.resolve("C.java"), "@RestController @RequestMapping(\"/api/v1/x\") class C {}");
        ApiVersioningAnalyzer.ApiVersioningAnalysisResult r2 = new ApiVersioningAnalyzer().analyze(src2);
        assertTrue(r2.hasVersionInPath());
        assertTrue(r2.findings().stream().noneMatch(f -> "NO_API_VERSIONING".equals(f.ruleId())));
    }

    @Test
    void controllerWithoutVersionBoundary(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("V.java"), "@RestController @RequestMapping(\"/api/v1/a\") class V{}");
        Files.writeString(src.resolve("U.java"), "@RestController @RequestMapping(\"/b\") class U{}");
        ApiVersioningAnalyzer.ApiVersioningAnalysisResult r = new ApiVersioningAnalyzer().analyze(root);
        assertTrue(r.hasVersionInPath());
        assertEquals(1, r.controllersWithoutVersionCount());
        assertTrue(r.findings().stream().anyMatch(f -> "CONTROLLER_WITHOUT_VERSION".equals(f.ruleId()) && "Low".equals(f.severity())));
    }

    @Test
    void mixedStrategiesBoundary(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("C.java"), "@RestController @RequestMapping(\"/api/v1/x\") class C { void m(@RequestParam String version){} }");
        ApiVersioningAnalyzer.ApiVersioningAnalysisResult r = new ApiVersioningAnalyzer().analyze(root);
        assertTrue(r.hasVersionInPath());
        assertTrue(r.hasVersionParam());
        assertTrue(r.mixedStrategies());
        assertTrue(r.findings().stream().anyMatch(f -> "MIXED_VERSIONING_STRATEGIES".equals(f.ruleId())));

        Path src2 = root.resolve("src2");
        Files.createDirectories(src2);
        Files.writeString(src2.resolve("C.java"), "@RestController @RequestMapping(\"/api/v1/x\") class C {}");
        ApiVersioningAnalyzer.ApiVersioningAnalysisResult r2 = new ApiVersioningAnalyzer().analyze(src2);
        assertFalse(r2.mixedStrategies());
        assertTrue(r2.findings().stream().noneMatch(f -> "MIXED_VERSIONING_STRATEGIES".equals(f.ruleId())));
    }

    @Test
    void deprecatedEndpointFinding(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.writeString(src.resolve("C.java"), "@RestController @RequestMapping(\"/api/v1/x\") class C { @Deprecated @GetMapping void x(){} }");
        ApiVersioningAnalyzer.ApiVersioningAnalysisResult r = new ApiVersioningAnalyzer().analyze(root);
        assertEquals(1, r.deprecatedEndpointCount());
        assertTrue(r.findings().stream().anyMatch(f -> "DEPRECATED_ENDPOINT".equals(f.ruleId()) && "Medium".equals(f.severity())));
    }

    @Test
    void findingAndResultAccessors() {
        ApiVersioningAnalyzer.ApiVersioningFinding f = new ApiVersioningAnalyzer.ApiVersioningFinding("R","High","fp","d","rec");
        assertEquals("R", f.ruleId());
        assertEquals("High", f.severity());
        assertEquals("fp", f.filePath());
        assertEquals("d", f.description());
        assertEquals("rec", f.recommendation());
        ApiVersioningAnalyzer.ApiVersioningFinding crit = new ApiVersioningAnalyzer.ApiVersioningFinding("C","Critical","fp","d","rec");
        ApiVersioningAnalyzer.ApiVersioningFinding med = new ApiVersioningAnalyzer.ApiVersioningFinding("M","Medium","fp","d","rec");
        ApiVersioningAnalyzer.ApiVersioningFinding low = new ApiVersioningAnalyzer.ApiVersioningFinding("L","Low","fp","d","rec");
        ApiVersioningAnalyzer.ApiVersioningAnalysisResult r = new ApiVersioningAnalyzer.ApiVersioningAnalysisResult(
                java.util.List.of(f, crit, med, low), 2,1,1,1,true,true,true,true);
        assertEquals(4, r.totalFindings());
        assertEquals(1, r.criticalCount());
        assertEquals(1, r.highCount());
        assertEquals(1, r.mediumCount());
        assertEquals(1, r.lowCount());
        assertEquals(2, r.controllerCount());
        assertEquals(1, r.controllersWithVersionCount());
        assertEquals(1, r.controllersWithoutVersionCount());
        assertEquals(1, r.deprecatedEndpointCount());
        assertTrue(r.hasVersionInPath());
        assertTrue(r.hasVersionParam());
        assertTrue(r.hasVersionHeader());
        assertTrue(r.mixedStrategies());
        assertTrue(r.hasHigh());
        assertTrue(r.hasCritical());
        String summary = r.toSummary();
        assertTrue(summary.contains("Controllers: 2"));
        assertTrue(summary.contains("Version in param: true"));
        assertTrue(summary.contains("Version in header: true"));
        assertTrue(summary.contains("Mixed strategies: true"));
        assertTrue(summary.contains("  Critical: 1"));
        assertTrue(summary.contains("  Medium: 1"));
        assertTrue(summary.contains("  Low: 1"));
        ApiVersioningAnalyzer.ApiVersioningAnalysisResult empty = new ApiVersioningAnalyzer.ApiVersioningAnalysisResult(
                java.util.List.of(), 0,0,0,0,false,false,false,false);
        assertFalse(empty.hasCritical());
        assertFalse(empty.hasHigh());
        assertEquals(0, empty.criticalCount());
        assertEquals(0, empty.highCount());
    }
}
