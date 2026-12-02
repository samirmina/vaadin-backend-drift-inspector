package com.backendmcp.benchmark;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class BenchmarkResultSchemaV2Test {
    @Test
    void defaultsAndAliases() {
        BenchmarkAnalyzer.BenchmarkResult r = new BenchmarkAnalyzer.BenchmarkResult(12L, List.of());
        assertEquals("2.0", r.schemaVersion);
        assertEquals("2.0", r.schemaVersion());
        assertEquals(12L, r.totalDurationMs);
        assertNotNull(r.analyzerResults);
        assertTrue(r.toSummary().contains("schemaVersion=2.0"));
    }

    @Test
    void nullNormalization() {
        BenchmarkAnalyzer.BenchmarkResult r = new BenchmarkAnalyzer.BenchmarkResult(" ", 1L, null);
        assertEquals("2.0", r.schemaVersion());
        assertNotNull(r.analyzerResults);
        assertTrue(r.analyzerResults.isEmpty());
    }

    @Test
    void toMapIncludesSchemaVersion() {
        BenchmarkAnalyzer.BenchmarkResult r = new BenchmarkAnalyzer.BenchmarkResult(5L, List.of());
        assertEquals("2.0", r.toMap().get("schemaVersion"));
        assertEquals(5L, r.toMap().get("totalDurationMs"));
    }
}
