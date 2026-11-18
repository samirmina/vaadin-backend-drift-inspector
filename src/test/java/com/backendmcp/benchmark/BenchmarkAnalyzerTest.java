package com.backendmcp.benchmark;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BenchmarkAnalyzerTest {

    @Test
    void testAnalyzerHasPrivateConstructor() {
        java.lang.reflect.Constructor<?> ctor = BenchmarkAnalyzer.class.getDeclaredConstructors()[0];
        assertTrue(java.lang.reflect.Modifier.isPrivate(ctor.getModifiers()));
    }

    @Test
    void testAnalyzerTimingFields() {
        BenchmarkAnalyzer.AnalyzerTiming timing = new BenchmarkAnalyzer.AnalyzerTiming(
                "test-analyzer", 3, java.util.List.of(10L, 20L, 30L)
        );

        assertEquals("test-analyzer", timing.analyzer);
        assertEquals(3, timing.iterations);
        assertEquals(10L, timing.minMs);
        assertEquals(30L, timing.maxMs);
        assertEquals(20L, timing.avgMs);
        assertEquals(60L, timing.totalMs);
        assertEquals(3, timing.timings.size());
    }

    @Test
    void testBenchmarkResultFields() {
        BenchmarkAnalyzer.AnalyzerTiming timing1 = new BenchmarkAnalyzer.AnalyzerTiming(
                "analyzer1", 3, java.util.List.of(10L, 20L, 30L)
        );
        BenchmarkAnalyzer.AnalyzerTiming timing2 = new BenchmarkAnalyzer.AnalyzerTiming(
                "analyzer2", 2, java.util.List.of(5L, 15L)
        );

        BenchmarkAnalyzer.BenchmarkResult result = new BenchmarkAnalyzer.BenchmarkResult(
                100L, java.util.List.of(timing1, timing2)
        );

        assertEquals(100L, result.totalDurationMs);
        assertEquals(2, result.analyzerResults.size());
    }

    @Test
    void testAnalyzerTimingWithEmptyTimings() {
        BenchmarkAnalyzer.AnalyzerTiming timing = new BenchmarkAnalyzer.AnalyzerTiming(
                "empty", 0, java.util.List.of()
        );

        assertEquals(0, timing.iterations);
        // With no timings, minMs stays at Long.MAX_VALUE
        assertEquals(Long.MAX_VALUE, timing.minMs);
        assertEquals(0L, timing.maxMs);
        assertEquals(0L, timing.avgMs);
        assertEquals(0L, timing.totalMs);
    }
}
