package com.backendmcp.analysis.refactoring;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class RefactoringSuggestionAnalyzerTest {

    @Test
    void analyzeDetectsRefactoringSignals(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        StringBuilder cls = new StringBuilder();
        cls.append("package com.example;\n");
        cls.append("public class BigService {\n");
        for (int i = 0; i < 18; i++) cls.append("  private String f").append(i).append(";\n");
        for (int i = 0; i < 22; i++) cls.append("  public void m").append(i).append("(){ int x = 1000; }\n");
        cls.append("  public void manyParams(int a,int b,int c,int d,int e,int f){ if(true){if(true){if(true){if(true){if(true){int y=2000;}}}}} }\n");
        cls.append("}\n");
        Files.writeString(src.resolve("BigService.java"), cls.toString());

        RefactoringSuggestionAnalyzer analyzer = new RefactoringSuggestionAnalyzer();
        RefactoringSuggestionAnalyzer.RefactoringSuggestionAnalysisResult result = analyzer.analyze(root);

        assertNotNull(result);
        assertNotNull(result.suggestions());
        assertTrue(result.totalSuggestions() >= 0);
        assertTrue(result.longParameterCount() >= 1);
        assertTrue(result.largeClassCount() >= 1 || result.godClassCount() >= 1);
        assertTrue(result.magicNumberCount() >= 1);
        assertTrue(result.deepNestingCount() >= 1);
        assertNotNull(result.toSummary());
        if (!result.suggestions().isEmpty()) {
            RefactoringSuggestionAnalyzer.RefactoringSuggestion s = result.suggestions().get(0);
            assertNotNull(s.ruleId());
            assertNotNull(s.severity());
            assertNotNull(s.filePath());
            assertNotNull(s.description());
            assertNotNull(s.recommendation());
            assertNotNull(s.action());
            assertTrue(s.lineNumber() >= 0);
        }
        assertTrue(result.highPriorityCount() >= 0);
        assertTrue(result.mediumPriorityCount() >= 0);
        assertTrue(result.lowPriorityCount() >= 0);
    }

    @Test
    void analyzeSmallCleanClass(@TempDir Path root) throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Small.java"), """
                package com.example;
                public class Small {
                  public int add(int a, int b){ return a + b; }
                }
                """);
        RefactoringSuggestionAnalyzer analyzer = new RefactoringSuggestionAnalyzer();
        RefactoringSuggestionAnalyzer.RefactoringSuggestionAnalysisResult result = analyzer.analyze(root);
        assertNotNull(result);
        assertNotNull(result.toSummary());
    }

    @Test
    void ignoresNonJavaAndDirectoriesAndReportsCounts(@TempDir Path root) throws Exception {
        Files.createDirectories(root.resolve("src/Fake.java"));
        Files.writeString(root.resolve("src/readme.txt"), "public class X { public void m(int a,int b,int c,int d,int e,int f){ int z=999; } }");
        Files.writeString(root.resolve("src/A.java"), "package x; public class A { public void m() { int a=0; int b=1; } }");
        RefactoringSuggestionAnalyzer.RefactoringSuggestionAnalysisResult r = new RefactoringSuggestionAnalyzer().analyze(root.resolve("src"));
        assertEquals(0, r.magicNumberCount());
        assertEquals(0, r.longParameterCount());
        assertEquals(0, r.totalSuggestions());

        Path src = root.resolve("src2");
        Files.createDirectories(src);
        StringBuilder sb = new StringBuilder("package x; public class B {\n");
        for (int i = 0; i < 16; i++) sb.append(" private int f").append(i).append(";\n");
        sb.append(" public void p(int a,int b,int c,int d,int e,int f){ int x=1234; if(true){if(true){if(true){if(true){if(true){x++;}}}}} }\n");
        sb.append("}\n");
        Files.writeString(src.resolve("B.java"), sb.toString());
        RefactoringSuggestionAnalyzer.RefactoringSuggestionAnalysisResult r2 = new RefactoringSuggestionAnalyzer().analyze(src);
        assertTrue(r2.longParameterCount() >= 1);
        assertTrue(r2.magicNumberCount() >= 1);
        assertTrue(r2.deepNestingCount() >= 1);
        assertTrue(r2.godClassCount() >= 1);
        assertTrue(r2.suggestions().stream().anyMatch(s -> "LONG_PARAMETER_LIST".equals(s.ruleId())));
        assertTrue(r2.suggestions().stream().anyMatch(s -> "MAGIC_NUMBER".equals(s.ruleId())));
        assertTrue(r2.suggestions().stream().anyMatch(s -> "DEEP_NESTING".equals(s.ruleId())));
        assertTrue(r2.suggestions().stream().anyMatch(s -> "GOD_CLASS".equals(s.ruleId())));
    }

    @Test
    void resultAccessorsAndSummaryBranches() {
        RefactoringSuggestionAnalyzer.RefactoringSuggestion high = new RefactoringSuggestionAnalyzer.RefactoringSuggestion("H", "High", "f", 1, "d", "r", "a");
        RefactoringSuggestionAnalyzer.RefactoringSuggestion medium = new RefactoringSuggestionAnalyzer.RefactoringSuggestion("M", "Medium", "f", 2, "d", "r", "a");
        RefactoringSuggestionAnalyzer.RefactoringSuggestion low = new RefactoringSuggestionAnalyzer.RefactoringSuggestion("L", "Low", "f", 3, "d", "r", "a");
        RefactoringSuggestionAnalyzer.RefactoringSuggestionAnalysisResult r = new RefactoringSuggestionAnalyzer.RefactoringSuggestionAnalysisResult(
                java.util.List.of(high, medium, low), 1, 2, 3, 4, 5, 6);
        assertEquals(3, r.totalSuggestions());
        assertEquals(1, r.highPriorityCount());
        assertEquals(1, r.mediumPriorityCount());
        assertEquals(1, r.lowPriorityCount());
        assertEquals(1, r.longMethodCount());
        assertEquals(2, r.largeClassCount());
        assertEquals(3, r.longParameterCount());
        assertEquals(4, r.deepNestingCount());
        assertEquals(5, r.magicNumberCount());
        assertEquals(6, r.godClassCount());
        String s = r.toSummary();
        assertTrue(s.contains("High priority: 1"));
        assertTrue(s.contains("[High]"));
        assertTrue(s.contains("Action: a"));
    }

    @Test
    void suggestionAccessors() {
        RefactoringSuggestionAnalyzer.RefactoringSuggestion s = new RefactoringSuggestionAnalyzer.RefactoringSuggestion(
                "TYPE","High","f.java",12,"desc","rec","action");
        assertEquals("TYPE", s.ruleId());
        assertEquals("High", s.severity());
        assertEquals("f.java", s.filePath());
        assertEquals(12, s.lineNumber());
        assertEquals("desc", s.description());
        assertEquals("rec", s.recommendation());
        assertEquals("action", s.action());
    }

}
