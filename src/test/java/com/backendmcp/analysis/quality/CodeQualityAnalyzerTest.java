package com.backendmcp.analysis.quality;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class CodeQualityAnalyzerTest {

    @Test
    void emptyProjectProducesSafeDefaults(@TempDir Path root) {
        CodeQualityAnalyzer analyzer = new CodeQualityAnalyzer();
        CodeQualityAnalyzer.CodeQualityAnalysisResult r = analyzer.analyze(root);
        assertNotNull(r);
        assertEquals(0, r.totalFindings());
        assertEquals(0, r.methodCount());
        assertEquals(0, r.classCount());
        assertEquals(0, r.highComplexityCount());
        assertEquals(0, r.longMethodCount());
        assertEquals(0, r.largeClassCount());
        assertEquals(0, r.magicNumberCount());
        assertEquals(0, r.longParameterListCount());
        assertEquals(0, r.deepNestingCount());
        assertFalse(r.hasCritical());
        assertFalse(r.hasHigh());
        assertNotNull(r.toSummary());
        assertNotNull(r.findings());
    }

    @Test
    void detectsLongParameterListMagicNumbersAndDeepNesting(@TempDir Path root) throws Exception {
        Files.createDirectories(root.resolve("src/main/java/com/example"));

        Files.writeString(root.resolve("src/main/java/com/example/BadQuality.java"),
                "package com.example;\n" +
                "public class BadQuality {\n" +
                "  public int many(int a, int b, int c, int d, int e, int f) {\n" +
                "    int x = 12345;\n" +
                "    if (a > 0) { if (b > 0) { if (c > 0) { if (d > 0) { if (e > 0) { return x + f; } } } } }\n" +
                "    return x;\n" +
                "  }\n" +
                "}\n");

        CodeQualityAnalyzer analyzer = new CodeQualityAnalyzer();
        CodeQualityAnalyzer.CodeQualityAnalysisResult r = analyzer.analyze(root);

        assertTrue(r.classCount() >= 1);
        assertTrue(r.methodCount() >= 1);
        assertTrue(r.longParameterListCount() >= 1);
        assertTrue(r.magicNumberCount() >= 1);
        assertTrue(r.deepNestingCount() >= 1);
        assertTrue(r.totalFindings() >= 3);

        assertTrue(r.findings().stream().anyMatch(f -> "LONG_PARAMETER_LIST".equals(f.ruleId())));
        assertTrue(r.findings().stream().anyMatch(f -> "MAGIC_NUMBER".equals(f.ruleId())));
        assertTrue(r.findings().stream().anyMatch(f -> "DEEP_NESTING".equals(f.ruleId())));

        String summary = r.toSummary();
        assertNotNull(summary);
        assertTrue(summary.contains("Code Quality Analysis Report"));
        assertTrue(summary.contains("Total findings"));
    }

    @Test
    void findingAccessors() {
        CodeQualityAnalyzer.CodeQualityFinding f = new CodeQualityAnalyzer.CodeQualityFinding("R", "Low", "fp", "d", "rec");
        assertEquals("R", f.ruleId());
        assertEquals("Low", f.severity());
        assertEquals("fp", f.filePath());
        assertEquals("d", f.description());
        assertEquals("rec", f.recommendation());
    }

    @Test
    void detectsLargeClassAndCountsMethodsOnlyAfterClassStart(@TempDir Path root) throws Exception {
        Files.createDirectories(root.resolve("src/main/java/com/example"));
        StringBuilder sb = new StringBuilder("package com.example;\npublic class Big {\n");
        sb.append("  public void pre() {}\n");
        for (int i = 0; i < 21; i++) sb.append("  public void m").append(i).append("() {}\n");
        sb.append("}\n");
        Files.writeString(root.resolve("src/main/java/com/example/Big.java"), sb.toString());

        CodeQualityAnalyzer.CodeQualityAnalysisResult r = new CodeQualityAnalyzer().analyze(root);
        assertTrue(r.largeClassCount() >= 1);
        assertTrue(r.findings().stream().anyMatch(f -> "LARGE_CLASS".equals(f.ruleId())));
        assertTrue(r.classCount() >= 1);
        assertTrue(r.methodCount() >= 22);
    }

    @Test
    void ignoresNonJavaAndZeroOneNumbers(@TempDir Path root) throws Exception {
        Files.createDirectories(root.resolve("src/Fake.java"));
        Files.writeString(root.resolve("src/readme.txt"), "public class X { public void m(int a,int b,int c,int d,int e,int f) { int z=9999; } }");
        Files.writeString(root.resolve("src/A.java"), "package x; public class A { public void m() { int a=0; int b=1; } }");
        CodeQualityAnalyzer.CodeQualityAnalysisResult r = new CodeQualityAnalyzer().analyze(root.resolve("src"));
        assertEquals(0, r.magicNumberCount());
        assertEquals(0, r.longParameterListCount());
        assertEquals(1, r.classCount());
    }

    @Test
    void resultCountersAndSummaryBranches() {
        java.util.List<CodeQualityAnalyzer.CodeQualityFinding> findings = java.util.List.of(
                new CodeQualityAnalyzer.CodeQualityFinding("C", "Critical", "f", "d", "r"),
                new CodeQualityAnalyzer.CodeQualityFinding("H", "High", "f", "d", "r"),
                new CodeQualityAnalyzer.CodeQualityFinding("M", "Medium", "f", "d", "r"),
                new CodeQualityAnalyzer.CodeQualityFinding("L", "Low", "f", "d", "r"));
        CodeQualityAnalyzer.CodeQualityAnalysisResult r = new CodeQualityAnalyzer.CodeQualityAnalysisResult(
                findings, java.util.List.of(), java.util.List.of(), 1, 2, 3, 4, 5, 6);
        assertEquals(4, r.totalFindings());
        assertEquals(1, r.criticalCount());
        assertEquals(1, r.highCount());
        assertEquals(1, r.mediumCount());
        assertEquals(1, r.lowCount());
        assertTrue(r.hasCritical());
        assertTrue(r.hasHigh());
        assertEquals(1, r.highComplexityCount());
        assertEquals(2, r.longMethodCount());
        assertEquals(3, r.largeClassCount());
        assertEquals(4, r.magicNumberCount());
        assertEquals(5, r.longParameterListCount());
        assertEquals(6, r.deepNestingCount());
        String s = r.toSummary();
        assertTrue(s.contains("Critical: 1"));
        assertTrue(s.contains("[Critical]"));
    }

    @Test
    void resultWithoutCriticalOrHigh() {
        CodeQualityAnalyzer.CodeQualityAnalysisResult r = new CodeQualityAnalyzer.CodeQualityAnalysisResult(
                java.util.List.of(new CodeQualityAnalyzer.CodeQualityFinding("M", "Medium", "f", "d", "r")),
                java.util.List.of(), java.util.List.of(), 0, 0, 0, 0, 0, 0);
        assertFalse(r.hasCritical());
        assertFalse(r.hasHigh());
    }
}
