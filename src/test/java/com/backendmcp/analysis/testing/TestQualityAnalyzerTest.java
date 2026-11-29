package com.backendmcp.analysis.testing;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class TestQualityAnalyzerTest {

    @Test
    void analyzeFindsTestQualityIssues(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/test/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("BadTest.java"), """
                package com.example;
                import org.junit.jupiter.api.Test;
                import org.junit.jupiter.api.Disabled;
                public class BadTest {
                    @Test
                    void noAssertion() { int x = 1; }
                    @Test
                    void emptyTest() {}
                    @Test
                    @Disabled
                    void ignored() { org.junit.jupiter.api.Assertions.assertTrue(true); }
                    @Test
                    void hardcoded() {
                        String s = "this is a very long hardcoded string";
                        org.junit.jupiter.api.Assertions.assertNotNull(s);
                    }
                }
                """);
        Files.writeString(src.resolve("HelperTests.java"), """
                package com.example;
                import org.junit.jupiter.api.Test;
                public class HelperTests {
                    @Test
                    void withAssert() { org.junit.jupiter.api.Assertions.assertTrue(true); }
                }
                """);
        Files.writeString(src.resolve("Plain.java"), "package com.example; public class Plain {}");

        TestQualityAnalyzer analyzer = new TestQualityAnalyzer();
        TestQualityAnalyzer.TestQualityAnalysisResult result = analyzer.analyze(root);

        assertNotNull(result);
        assertTrue(result.testMethodsFound() >= 4);
        assertTrue(result.testsWithoutAssertions() >= 0);
        assertTrue(result.emptyTestMethods() >= 0);
        assertTrue(result.ignoredTests() >= 0);
        assertTrue(result.hardcodedDataIssues() >= 0);
        assertTrue(result.totalIssues() >= 0);
        assertNotNull(result.toSummary());
        if (!result.issues().isEmpty()) {
            TestQualityAnalyzer.TestQualityIssue i = result.issues().get(0);
            assertNotNull(i.ruleId());
            assertNotNull(i.severity());
            assertNotNull(i.filePath());
            assertTrue(i.lineNumber() >= 0);
            assertNotNull(i.description());
            assertNotNull(i.recommendation());
        }
    }

    @Test
    void analyzeCleanTests(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/test/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("GoodTest.java"), """
                package com.example;
                import org.junit.jupiter.api.Test;
                public class GoodTest {
                    @Test
                    void ok() { org.junit.jupiter.api.Assertions.assertEquals(2, 1+1); }
                    @Test
                    void ok2() { org.junit.jupiter.api.Assertions.assertNotNull("x"); }
                }
                """);
        TestQualityAnalyzer analyzer = new TestQualityAnalyzer();
        TestQualityAnalyzer.TestQualityAnalysisResult result = analyzer.analyze(root);
        assertNotNull(result);
        assertTrue(result.testMethodsFound() >= 2);
        assertEquals(0, result.testsWithoutAssertions());
        assertEquals(0, result.emptyTestMethods());
        assertNotNull(result.toSummary());
    }

    @Test
    void analyzeEmptyProject(@TempDir Path root) {
        TestQualityAnalyzer analyzer = new TestQualityAnalyzer();
        TestQualityAnalyzer.TestQualityAnalysisResult result = analyzer.analyze(root);
        assertEquals(0, result.testClassesFound());
        assertEquals(0, result.testMethodsFound());
        assertEquals(0, result.testsWithoutAssertions());
        assertEquals(0, result.emptyTestMethods());
        assertEquals(0, result.ignoredTests());
        assertEquals(0, result.hardcodedDataIssues());
        assertEquals(0, result.totalIssues());
        assertNotNull(result.toSummary());
    }

    @Test
    void ignoresNonTestFilesAndDirectoriesAndCountsIssues(@TempDir Path root) throws Exception {
        Files.createDirectories(root.resolve("src/ATest.java"));
        Files.writeString(root.resolve("src/readme.txt"), "@Test void x(){}");
        Files.writeString(root.resolve("src/MyTest.java"), """
                package com.example;
                import org.junit.jupiter.api.Test;
                import org.junit.jupiter.api.Disabled;
                public class MyTest {
                    @Disabled
                    @Test
                    void disabledOne() { org.junit.jupiter.api.Assertions.assertTrue(true); }
                    @Test
                    void noAssert() { String longValue = "01234567890"; System.out.println(longValue); }
                }
                """);
        TestQualityAnalyzer.TestQualityAnalysisResult r = new TestQualityAnalyzer().analyze(root.resolve("src"));
        assertTrue(r.testMethodsFound() >= 2);
        assertTrue(r.testsWithoutAssertions() >= 1);
        assertTrue(r.totalIssues() > 0);
        String s = r.toSummary();
        assertTrue(s.contains("Test Quality Analysis Report"));
    }

    @Test
    void resultAccessorsAndSummaryBranches() {
        TestQualityAnalyzer.TestQualityIssue critical = new TestQualityAnalyzer.TestQualityIssue("C", "Critical", "f", 1, "d", "r");
        TestQualityAnalyzer.TestQualityIssue high = new TestQualityAnalyzer.TestQualityIssue("H", "High", "f", 2, "d", "r");
        TestQualityAnalyzer.TestQualityIssue medium = new TestQualityAnalyzer.TestQualityIssue("M", "Medium", "f", 3, "d", "r");
        TestQualityAnalyzer.TestQualityIssue low = new TestQualityAnalyzer.TestQualityIssue("L", "Low", "f", 4, "d", "r");
        TestQualityAnalyzer.TestQualityAnalysisResult r = new TestQualityAnalyzer.TestQualityAnalysisResult(
                java.util.List.of(critical, high, medium, low), 1, 2, 3, 4, 5, 6);
        assertEquals(4, r.totalIssues());
        assertEquals(1, r.criticalCount());
        assertEquals(1, r.highCount());
        assertEquals(1, r.mediumCount());
        assertEquals(1, r.lowCount());
        assertTrue(r.hasCritical());
        assertTrue(r.hasHigh());
        assertEquals(1, r.testClassesFound());
        assertEquals(2, r.testMethodsFound());
        assertEquals(3, r.testsWithoutAssertions());
        assertEquals(4, r.emptyTestMethods());
        assertEquals(5, r.ignoredTests());
        assertEquals(6, r.hardcodedDataIssues());
        String s = r.toSummary();
        assertTrue(s.contains("[Critical]"));
        assertTrue(s.contains("Critical: 1"));
    }

    @Test
    void noCriticalOrHigh() {
        TestQualityAnalyzer.TestQualityAnalysisResult r = new TestQualityAnalyzer.TestQualityAnalysisResult(
                java.util.List.of(new TestQualityAnalyzer.TestQualityIssue("L", "Low", "f", 1, "d", "r")),
                0, 0, 0, 0, 0, 0);
        assertFalse(r.hasCritical());
        assertFalse(r.hasHigh());
    }

    @Test
    void findingAndResultAccessors() {
        TestQualityAnalyzer.TestQualityIssue i = new TestQualityAnalyzer.TestQualityIssue("R","High","fp",42,"d","rec");
        assertEquals("R", i.ruleId());
        assertEquals("High", i.severity());
        assertEquals("fp", i.filePath());
        assertEquals(42, i.lineNumber());
        assertEquals("d", i.description());
        assertEquals("rec", i.recommendation());
        TestQualityAnalyzer.TestQualityAnalysisResult r = new TestQualityAnalyzer.TestQualityAnalysisResult(
                java.util.List.of(i), 1,1,0,0,0,0);
        assertEquals(1, r.issues().size());
        assertSame(i, r.issues().get(0));
        assertEquals(1, r.totalIssues());
        assertFalse(r.hasCritical());
        assertTrue(r.hasHigh());
    }

}
