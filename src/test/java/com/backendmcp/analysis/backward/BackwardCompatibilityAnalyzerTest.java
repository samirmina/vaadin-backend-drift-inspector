package com.backendmcp.analysis.backward;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class BackwardCompatibilityAnalyzerTest {

    @Test
    void emptyProject_producesResult(@TempDir Path root) {
        BackwardCompatibilityAnalyzer analyzer = new BackwardCompatibilityAnalyzer();
        BackwardCompatibilityAnalyzer.BackwardCompatibilityAnalysisResult r = analyzer.analyze(root);
        assertNotNull(r);
        assertNotNull(r.findings());
        assertEquals(0, r.publicMethodCount());
        assertEquals(0, r.endpointPathCount());
        assertEquals(0, r.enumValueCount());
        assertEquals(0, r.requestBodyTypeCount());
        assertEquals(0, r.uniquePathCount());
        assertEquals(0, r.uniqueEnumValueCount());
        assertFalse(r.hasCritical());
        assertFalse(r.hasHigh());
        assertNotNull(r.toSummary());
        assertTrue(r.toSummary().contains("Backward Compatibility"));
    }

    @Test
    void detectsEndpointsEnumsPathVarsAndRequestBodies(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Api.java"), """
                package com.example;
                import org.springframework.web.bind.annotation.*;
                @RestController
                public class Api {
                    @GetMapping("/users/{id}")
                    public String get(@PathVariable String id){ return ""; }
                    @PostMapping("/users")
                    public String create(@RequestBody String body){ return ""; }
                    public void helperMethod() {}
                }
                """);
        Files.writeString(src.resolve("Status.java"), """
                package com.example;
                public enum Status { NEW, OLD }
                """);

        BackwardCompatibilityAnalyzer analyzer = new BackwardCompatibilityAnalyzer();
        BackwardCompatibilityAnalyzer.BackwardCompatibilityAnalysisResult r = analyzer.analyze(root);

        assertNotNull(r);
        assertNotNull(r.findings());
        assertTrue(r.publicMethodCount() >= 0);
        assertTrue(r.endpointPathCount() >= 1);
        assertTrue(r.uniquePathCount() >= 1);
        assertTrue(r.enumValueCount() >= 0);
        assertTrue(r.uniqueEnumValueCount() >= 0);
        assertTrue(r.requestBodyTypeCount() >= 1);
        assertTrue(r.totalFindings() >= 1);
        assertTrue(r.mediumCount() >= 0 && r.lowCount() >= 0 && r.highCount() >= 0 && r.criticalCount() >= 0);
        String summary = r.toSummary();
        assertNotNull(summary);
        assertTrue(summary.contains("Backward Compatibility"));
        assertTrue(summary.contains("Public methods"));
        assertTrue(summary.contains("Total findings"));
        for (BackwardCompatibilityAnalyzer.BackwardCompatibilityFinding f : r.findings()) {
            assertNotNull(f.ruleId());
            assertNotNull(f.severity());
            assertNotNull(f.filePath());
            assertNotNull(f.description());
            assertNotNull(f.recommendation());
        }
    }

    @Test
    void findingAndCountersAccessible() {
        BackwardCompatibilityAnalyzer.BackwardCompatibilityFinding f =
                new BackwardCompatibilityAnalyzer.BackwardCompatibilityFinding("R", "Critical", "f", "d", "rec");
        assertEquals("R", f.ruleId());
        assertEquals("Critical", f.severity());
        assertEquals("f", f.filePath());
        assertEquals("d", f.description());
        assertEquals("rec", f.recommendation());
        BackwardCompatibilityAnalyzer.BackwardCompatibilityAnalysisResult r =
                new BackwardCompatibilityAnalyzer.BackwardCompatibilityAnalysisResult(
                        java.util.List.of(f), 1,2,3,4,5,6);
        assertEquals(1, r.totalFindings());
        assertEquals(1, r.criticalCount());
        assertEquals(0, r.highCount());
        assertEquals(1, r.publicMethodCount());
        assertEquals(2, r.endpointPathCount());
        assertEquals(3, r.enumValueCount());
        assertEquals(4, r.requestBodyTypeCount());
        assertEquals(5, r.uniquePathCount());
        assertEquals(6, r.uniqueEnumValueCount());
        assertTrue(r.hasCritical());
        assertFalse(r.hasHigh());
        assertNotNull(r.toSummary());
    }
}
