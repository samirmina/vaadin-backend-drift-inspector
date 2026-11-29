package com.backendmcp.benchmark;

import com.backendmcp.platform.BuildSystem;
import com.backendmcp.platform.TargetProject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class JProfilerBenchmarkRunnerTest {
    @TempDir Path tempDir;

    private TargetProject project() {
        return new TargetProject(tempDir, BuildSystem.MAVEN, "p", "1.0.0", List.of(), Map.of(), List.of());
    }

    @Test
    void runsBenchmarksAndExportsFiles() throws Exception {
        JProfilerBenchmarkRunner runner = new JProfilerBenchmarkRunner(project(), new JProfilerBenchmarkRunner.BenchmarkConfig(1, 0, 0, false, new java.util.LinkedHashMap<>()));
        runner.registerBenchmark("ok", () -> { int x = 1 + 1; return null; });
        runner.registerBenchmark("fail", () -> { throw new RuntimeException("boom"); });
        List<JProfilerBenchmarkRunner.BenchmarkResult> results = runner.runBenchmarks();
        assertEquals(2, results.size());
        Path out = tempDir.resolve("target/benchmark-results");
        assertTrue(Files.exists(out.resolve("benchmark-results.csv")));
        assertTrue(Files.exists(out.resolve("benchmark-results.json")));
        assertTrue(Files.exists(out.resolve("benchmark.jps")));
        String csv = Files.readString(out.resolve("benchmark-results.csv"));
        assertTrue(csv.contains("ok,"));
        String json = Files.readString(out.resolve("benchmark-results.json"));
        assertTrue(json.contains("\"name\":\"ok\""));
        String jps = Files.readString(out.resolve("benchmark.jps"));
        assertTrue(jps.contains("<jprofiler-session>"));
    }

    @Test
    void configAndResultRecords() {
        JProfilerBenchmarkRunner.BenchmarkConfig c = new JProfilerBenchmarkRunner.BenchmarkConfig();
        assertEquals(10, c.iterations());
        assertEquals(3, c.warmupIterations());
        assertEquals(500, c.delayBetweenIterationsMs());
        assertFalse(c.enableJFR());
        assertNotNull(c.benchmarks());

        JProfilerBenchmarkRunner.BenchmarkResult r = new JProfilerBenchmarkRunner.BenchmarkResult("n",1,2,3,4,java.time.Instant.EPOCH);
        assertEquals("n", r.name());
        assertEquals(1, r.durationMs());
        assertEquals(2, r.memoryDeltaBytes());
        assertEquals(3, r.cpuDeltaNs());
        assertEquals(4, r.threadCount());
        assertEquals(java.time.Instant.EPOCH, r.timestamp());
    }
}
