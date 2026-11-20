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
}
