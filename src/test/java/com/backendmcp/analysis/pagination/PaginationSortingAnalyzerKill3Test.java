package com.backendmcp.analysis.pagination;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;

class PaginationSortingAnalyzerKill3Test {
    @TempDir Path root;

    @Test
    void analyze_ignoresNonFileEntries() throws Exception {
        // directories named like java files should not be analyzed as files
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src.resolve("NotAFile.java"));
        Files.writeString(src.resolve("Real.java"), "package com.example; class Real {}");
        PaginationSortingAnalyzer.PaginationSortingAnalysisResult r = new PaginationSortingAnalyzer().analyze(root);
        assertEquals(0, r.controllerCount());
    }

    @Test
    void findingAccessorsReturnValues() {
        PaginationSortingAnalyzer.PaginationSortingFinding f = new PaginationSortingAnalyzer.PaginationSortingFinding(
                "RULE", "High", "path/File.java", "desc", "rec");
        assertEquals("RULE", f.ruleId());
        assertEquals("High", f.severity());
        assertEquals("path/File.java", f.filePath());
        assertEquals("desc", f.description());
        assertEquals("rec", f.recommendation());
    }
}
