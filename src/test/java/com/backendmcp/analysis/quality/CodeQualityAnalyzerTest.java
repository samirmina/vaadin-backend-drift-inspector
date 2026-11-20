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
}
