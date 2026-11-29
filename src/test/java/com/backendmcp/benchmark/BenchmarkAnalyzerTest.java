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

    @Test
    void benchmarkResultAccessors() {
        BenchmarkAnalyzer.AnalyzerTiming t = new BenchmarkAnalyzer.AnalyzerTiming("a", 3, java.util.List.of(10L,20L,30L));
        assertEquals("a", t.analyzer);
        assertEquals(3, t.iterations);
        assertEquals(10L, t.minMs);
        assertEquals(30L, t.maxMs);
        assertEquals(20L, t.avgMs);
        assertEquals(60L, t.totalMs);
        BenchmarkAnalyzer.AnalyzerTiming boundaries = new BenchmarkAnalyzer.AnalyzerTiming("b", 4, java.util.List.of(5L,5L,10L,1L));
        assertEquals(1L, boundaries.minMs);
        assertEquals(10L, boundaries.maxMs);
        assertEquals(5L, boundaries.avgMs);
        BenchmarkAnalyzer.BenchmarkResult r = new BenchmarkAnalyzer.BenchmarkResult(100L, java.util.List.of(t));
        assertEquals(100L, r.totalDurationMs);
        assertEquals(1, r.analyzerResults.size());
        assertSame(t, r.analyzerResults.get(0));
        assertEquals("a", t.toMap().get("analyzer"));
        assertEquals(100L, r.toMap().get("totalDurationMs"));
    }

}
