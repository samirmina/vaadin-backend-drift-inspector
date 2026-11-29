package com.backendmcp.benchmark;

import com.backendmcp.platform.BuildSystem;
import com.backendmcp.platform.TargetProject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class JProfilerBenchmarkRunnerMutation2Test {
    @TempDir Path tempDir;

    private TargetProject project() {
        return new TargetProject(tempDir, BuildSystem.MAVEN, "p", "1.0.0", List.of(), Map.of(), List.of());
    }

    @Test
    void exportsEscapeCsvAndXml() throws Exception {
        JProfilerBenchmarkRunner runner = new JProfilerBenchmarkRunner(project(), new JProfilerBenchmarkRunner.BenchmarkConfig(1,0,0,false,new LinkedHashMap<>()));
        runner.registerBenchmark("a,b\"c\n", () -> null);
        runner.registerBenchmark("plain", () -> null);
        runner.runBenchmarks();
        Path out = tempDir.resolve("target/benchmark-results");
        String csv = Files.readString(out.resolve("benchmark-results.csv"));
        assertTrue(csv.contains("\"a,b\"\"c")); // escaped csv
        assertTrue(csv.contains("plain,"));
        String json = Files.readString(out.resolve("benchmark-results.json"));
        assertTrue(json.contains("\"name\":\"plain\""));
        String jps = Files.readString(out.resolve("benchmark.jps"));
        assertTrue(jps.contains("<name>plain</name>"));
        assertTrue(jps.contains("<jprofiler-session>"));
        assertTrue(jps.contains("<project>"));
    }

    @Test
    void warmupAndDelayBranchesExecute() throws Exception {
        JProfilerBenchmarkRunner runner = new JProfilerBenchmarkRunner(project(), new JProfilerBenchmarkRunner.BenchmarkConfig(2,1,1,false,new LinkedHashMap<>()));
        runner.registerBenchmark("b", () -> null);
        List<JProfilerBenchmarkRunner.BenchmarkResult> r = runner.runBenchmarks();
        assertEquals(3, r.size()); // 1 warmup + 2 iterations
        assertTrue(r.get(0).durationMs() >= 0);
        assertNotNull(r.get(0).timestamp());
    }

    @Test
    void registerWithSetupAndTeardownRunsAll() throws Exception {
        JProfilerBenchmarkRunner runner = new JProfilerBenchmarkRunner(project(), new JProfilerBenchmarkRunner.BenchmarkConfig(1,0,0,false,new LinkedHashMap<>()));
        java.util.concurrent.atomic.AtomicInteger n = new java.util.concurrent.atomic.AtomicInteger();
        runner.registerBenchmark("x", n::incrementAndGet, n::incrementAndGet, n::incrementAndGet);
        runner.runBenchmarks();
        assertEquals(3, n.get());
    }
}
