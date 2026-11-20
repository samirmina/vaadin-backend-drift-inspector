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
}
