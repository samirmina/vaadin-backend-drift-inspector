package com.backendmcp.analysis.pagination;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;

class PaginationSortingAnalyzerKill5Test {
    @TempDir Path root;

    @Test
    void nonRegularFilesAreIgnoredByFilter() throws Exception {
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src.resolve("Fake.java"));
        Files.writeString(src.resolve("Real.java"), "package com.example; class Real {}");
        // Fake.java is a directory - filter(Files::isRegularFile) should skip it
        PaginationSortingAnalyzer.PaginationSortingAnalysisResult r = new PaginationSortingAnalyzer().analyze(root);
        assertEquals(0, r.controllerCount());
        assertEquals(0, r.totalFindings());
    }
}
