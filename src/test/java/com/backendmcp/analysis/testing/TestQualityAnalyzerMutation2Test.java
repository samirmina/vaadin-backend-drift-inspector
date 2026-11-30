package com.backendmcp.analysis.testing;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

class TestQualityAnalyzerMutation2Test {
    @Test
    void detectsIssuesAndCounts(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/test/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("SampleTest.java"), """
                package com.example;
                import org.junit.jupiter.api.Test;
                import org.junit.jupiter.api.Disabled;
                public class SampleTest {
                    @Test
                    void noAssert() { int x = 1; }
                    @Test
                    void empty() {}
                    @Disabled
                    @Test
                    void ignored() { org.junit.jupiter.api.Assertions.assertTrue(true); }
                    @Test
                    void hardcoded() {
                        String s = "12345678901";
                        org.junit.jupiter.api.Assertions.assertNotNull(s);
                    }
                }
                """);
        TestQualityAnalyzer.TestQualityAnalysisResult r = new TestQualityAnalyzer().analyze(root);
        assertEquals(0, r.testClassesFound());
        assertTrue(r.testMethodsFound() >= 4);
        assertTrue(r.testsWithoutAssertions() >= 1);
        assertTrue(r.emptyTestMethods() >= 1);
        assertTrue(r.ignoredTests() >= 1);
        assertTrue(r.hardcodedDataIssues() >= 1);
        assertTrue(r.totalIssues() >= 4);
        assertTrue(r.criticalCount() >= 1);
        assertTrue(r.highCount() >= 1);
        assertTrue(r.mediumCount() >= 1);
        assertTrue(r.lowCount() >= 1);
        assertTrue(r.hasCritical());
        assertTrue(r.hasHigh());
        String s = r.toSummary();
        assertTrue(s.contains("Test Quality Analysis Report"));
        assertTrue(s.contains("Test classes found:"));
        assertTrue(s.contains("Ignored tests:"));
        assertTrue(s.contains("Hardcoded test data:"));
        assertTrue(s.contains("Recommendation:"));
        TestQualityAnalyzer.TestQualityIssue i = r.issues().stream().filter(x -> "EMPTY_TEST_METHOD".equals(x.ruleId())).findFirst().orElseThrow();
        assertEquals("Critical", i.severity());
        assertTrue(i.lineNumber() > 0);
        assertTrue(i.description().contains("empty"));
    }
}
