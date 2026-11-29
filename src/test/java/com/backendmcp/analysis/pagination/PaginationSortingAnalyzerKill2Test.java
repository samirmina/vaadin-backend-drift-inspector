package com.backendmcp.analysis.pagination;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PaginationSortingAnalyzerKill2Test {
    @TempDir Path root;

    @Test
    void resultCountsAndBooleansReflectFindings() throws Exception {
        PaginationSortingAnalyzer.PaginationSortingFinding critical = new PaginationSortingAnalyzer.PaginationSortingFinding("R1","Critical","f","d","r");
        PaginationSortingAnalyzer.PaginationSortingFinding high = new PaginationSortingAnalyzer.PaginationSortingFinding("R2","High","f","d","r");
        PaginationSortingAnalyzer.PaginationSortingFinding medium = new PaginationSortingAnalyzer.PaginationSortingFinding("R3","Medium","f","d","r");
        PaginationSortingAnalyzer.PaginationSortingFinding low = new PaginationSortingAnalyzer.PaginationSortingFinding("R4","Low","f","d","r");
        PaginationSortingAnalyzer.PaginationSortingAnalysisResult result = new PaginationSortingAnalyzer.PaginationSortingAnalysisResult(
                List.of(critical, high, medium, low), 1, 0, 1, 1, false, false, false, false);

        assertEquals(4, result.totalFindings());
        assertEquals(1, result.criticalCount());
        assertEquals(1, result.highCount());
        assertEquals(1, result.mediumCount());
        assertEquals(1, result.lowCount());
        assertTrue(result.hasCritical());
        assertTrue(result.hasHigh());
    }

    @Test
    void hasCriticalAndHasHighFalseWhenNoMatchingSeverity() {
        PaginationSortingAnalyzer.PaginationSortingFinding low = new PaginationSortingAnalyzer.PaginationSortingFinding("R4","Low","f","d","r");
        PaginationSortingAnalyzer.PaginationSortingAnalysisResult result = new PaginationSortingAnalyzer.PaginationSortingAnalysisResult(
                List.of(low), 0, 0, 0, 0, false, false, false, false);
        assertEquals(0, result.criticalCount());
        assertEquals(0, result.highCount());
        assertEquals(1, result.lowCount());
        assertEquals(1, result.totalFindings());
        assertFalse(result.hasCritical());
        assertFalse(result.hasHigh());
    }

    @Test
    void toSummaryContainsKeyCounts() {
        PaginationSortingAnalyzer.PaginationSortingFinding low = new PaginationSortingAnalyzer.PaginationSortingFinding("R4","Low","f","d","r");
        PaginationSortingAnalyzer.PaginationSortingAnalysisResult result = new PaginationSortingAnalyzer.PaginationSortingAnalysisResult(
                List.of(low), 2, 1, 1, 0, true, true, true, false);
        String summary = result.toSummary();
        assertNotNull(summary);
        assertTrue(summary.contains("Pagination & Sorting Analysis Report"));
        assertTrue(summary.contains("Controllers: 2"));
        assertTrue(summary.contains("Total findings: 1"));
    }
}
