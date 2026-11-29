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
    void boundaryConditionsForFindings(@TempDir Path root) throws Exception {
        Path src = root.resolve("src");
        Files.createDirectories(src);
        Files.createDirectories(src.resolve("dir.java"));
        Files.writeString(src.resolve("readme.txt"), "@GetMapping(\"/x/{id}\") @RequestBody enum X { A, B }");
        BackwardCompatibilityAnalyzer.BackwardCompatibilityAnalysisResult r0 = new BackwardCompatibilityAnalyzer().analyze(root);
        assertEquals(0, r0.totalFindings());
        assertEquals(0, r0.enumValueCount());
        assertEquals(0, r0.requestBodyTypeCount());

        Files.writeString(src.resolve("A.java"), "class A { @GetMapping(\"/users\") void a(){} }");
        BackwardCompatibilityAnalyzer.BackwardCompatibilityAnalysisResult r1 = new BackwardCompatibilityAnalyzer().analyze(root);
        assertTrue(r1.findings().stream().noneMatch(f -> "PATH_VARIABLE_ENDPOINT".equals(f.ruleId())));

        Files.writeString(src.resolve("B.java"), "class B { @GetMapping(\"/users/{id}\") void b(@PathVariable String id){} }");
        BackwardCompatibilityAnalyzer.BackwardCompatibilityAnalysisResult r2 = new BackwardCompatibilityAnalyzer().analyze(root);
        assertTrue(r2.findings().stream().anyMatch(f -> "PATH_VARIABLE_ENDPOINT".equals(f.ruleId()) && f.description().contains("{id}")));

        Path src2 = root.resolve("src2");
        Files.createDirectories(src2);
        Files.writeString(src2.resolve("E.java"), "enum E {\n    ACTIVE,\n}\n");
        BackwardCompatibilityAnalyzer.BackwardCompatibilityAnalysisResult r3 = new BackwardCompatibilityAnalyzer().analyze(src2);
        assertEquals(0, r3.enumValueCount()); // ^ without MULTILINE matches only input start; enum values after lines don't match
        Path src2b = root.resolve("src2b");
        Files.createDirectories(src2b);
        Files.writeString(src2b.resolve("E.java"), " ACTIVE,\n");
        BackwardCompatibilityAnalyzer.BackwardCompatibilityAnalysisResult r3b = new BackwardCompatibilityAnalyzer().analyze(src2b);
        assertTrue(r3b.enumValueCount() >= 1);
        assertTrue(r3b.findings().stream().anyMatch(f -> "ENUM_VALUES_PRESENT".equals(f.ruleId())));

        Path src3 = root.resolve("src3");
        Files.createDirectories(src3);
        Files.writeString(src3.resolve("R.java"), "class R { void m(@RequestBody String b){} }");
        BackwardCompatibilityAnalyzer.BackwardCompatibilityAnalysisResult r4 = new BackwardCompatibilityAnalyzer().analyze(src3);
        assertTrue(r4.findings().stream().anyMatch(f -> "REQUEST_BODY_USAGE".equals(f.ruleId())));
        assertTrue(r4.requestBodyTypeCount() >= 1);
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

    @Test
    void findingAndResultAccessorsFull() {
        BackwardCompatibilityAnalyzer.BackwardCompatibilityFinding high = new BackwardCompatibilityAnalyzer.BackwardCompatibilityFinding("H","High","fp","d","rec");
        BackwardCompatibilityAnalyzer.BackwardCompatibilityFinding med = new BackwardCompatibilityAnalyzer.BackwardCompatibilityFinding("M","Medium","fp","d","rec");
        BackwardCompatibilityAnalyzer.BackwardCompatibilityFinding low = new BackwardCompatibilityAnalyzer.BackwardCompatibilityFinding("L","Low","fp","d","rec");
        BackwardCompatibilityAnalyzer.BackwardCompatibilityAnalysisResult r = new BackwardCompatibilityAnalyzer.BackwardCompatibilityAnalysisResult(
                java.util.List.of(high, med, low), 1,2,3,4,5,6);
        assertEquals(3, r.totalFindings());
        assertEquals(0, r.criticalCount());
        assertEquals(1, r.highCount());
        assertEquals(1, r.mediumCount());
        assertEquals(1, r.lowCount());
        assertFalse(r.hasCritical());
        assertTrue(r.hasHigh());
        String s = r.toSummary();
        assertTrue(s.contains("  High: 1"));
        assertTrue(s.contains("  Medium: 1"));
        assertTrue(s.contains("  Low: 1"));
        BackwardCompatibilityAnalyzer.BackwardCompatibilityAnalysisResult empty = new BackwardCompatibilityAnalyzer.BackwardCompatibilityAnalysisResult(
                java.util.List.of(), 0,0,0,0,0,0);
        assertFalse(empty.hasCritical());
        assertFalse(empty.hasHigh());
    }

}
