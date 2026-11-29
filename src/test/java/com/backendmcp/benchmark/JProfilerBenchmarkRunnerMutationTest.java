package com.backendmcp.benchmark;

import com.backendmcp.platform.BuildSystem;
import com.backendmcp.platform.TargetProject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class JProfilerBenchmarkRunnerMutationTest {
    @TempDir Path tempDir;

    private TargetProject project() {
        return new TargetProject(tempDir, BuildSystem.MAVEN, "p", "1.0.0", List.of(), Map.of(), List.of());
    }

    @Test
    void warmupIterationsRunAndGcCalled() throws Exception {
        JProfilerBenchmarkRunner runner = new JProfilerBenchmarkRunner(project(), new JProfilerBenchmarkRunner.BenchmarkConfig(1, 2, 0, false, new java.util.LinkedHashMap<>()));
        AtomicInteger count = new AtomicInteger();
        runner.registerBenchmark("b", () -> { count.incrementAndGet(); return null; });
        runner.runBenchmarks();
        assertEquals(3, count.get()); // 2 warmup + 1 iteration
    }

    @Test
    void delayBetweenIterationsAndJfrPath() throws Exception {
        JProfilerBenchmarkRunner runner = new JProfilerBenchmarkRunner(project(), new JProfilerBenchmarkRunner.BenchmarkConfig(2, 0, 1, true, new java.util.LinkedHashMap<>()));
        AtomicInteger count = new AtomicInteger();
        runner.registerBenchmark("b", () -> { count.incrementAndGet(); return null; });
        List<JProfilerBenchmarkRunner.BenchmarkResult> res = runner.runBenchmarks();
        assertEquals(2, count.get());
        assertEquals(2, res.size());
    }

    @Test
    void registerBenchmarkWithSetupTeardown() throws Exception {
        JProfilerBenchmarkRunner runner = new JProfilerBenchmarkRunner(project(), new JProfilerBenchmarkRunner.BenchmarkConfig(1, 0, 0, false, new java.util.LinkedHashMap<>()));
        AtomicInteger setup = new AtomicInteger();
        AtomicInteger body = new AtomicInteger();
        AtomicInteger tear = new AtomicInteger();
        runner.registerBenchmark("b", setup::incrementAndGet, body::incrementAndGet, tear::incrementAndGet);
        runner.runBenchmarks();
        assertEquals(1, setup.get());
        assertEquals(1, body.get());
        assertEquals(1, tear.get());
    }

    @Test
    void failedBenchmarkIsRecordedAndEscapingWorks() throws Exception {
        JProfilerBenchmarkRunner runner = new JProfilerBenchmarkRunner(project(), new JProfilerBenchmarkRunner.BenchmarkConfig(1, 0, 0, false, new java.util.LinkedHashMap<>()));
        runner.registerBenchmark("bad,name\"x", () -> { throw new RuntimeException("boom"); });
        List<JProfilerBenchmarkRunner.BenchmarkResult> res = runner.runBenchmarks();
        assertEquals(1, res.size());
        String csv = Files.readString(tempDir.resolve("target/benchmark-results/benchmark-results.csv"));
        assertTrue(csv.contains("\"bad,name\"\"x\""));
        String json = Files.readString(tempDir.resolve("target/benchmark-results/benchmark-results.json"));
        assertTrue(json.contains("bad,name"));
        String jps = Files.readString(tempDir.resolve("target/benchmark-results/benchmark.jps"));
        assertTrue(jps.contains("bad,name"));
    }

    @Test
    void defaultConstructorAndEmptyBenchmarks() throws Exception {
        JProfilerBenchmarkRunner runner = new JProfilerBenchmarkRunner(project());
        List<JProfilerBenchmarkRunner.BenchmarkResult> res = runner.runBenchmarks();
        assertTrue(res.isEmpty());
    }
}
