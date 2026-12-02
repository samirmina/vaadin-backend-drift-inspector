package com.backendmcp.benchmark;

import com.backendmcp.platform.TargetProject;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.io.BufferedWriter;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Supplier;

/**
 * JProfiler-compatible benchmark runner for performance testing.
 * Runs benchmarks and exports results in JProfiler-compatible format (.jps, .csv, .json).
 */
public class JProfilerBenchmarkRunner {
    private static final Logger log = LoggerFactory.getLogger(JProfilerBenchmarkRunner.class);

    private final TargetProject project;
    private final BenchmarkConfig config;
    private final List<BenchmarkResult> results = Collections.synchronizedList(new ArrayList<>());

    public JProfilerBenchmarkRunner(TargetProject project, BenchmarkConfig config) {
        this.project = project;
        this.config = config;
    }

    public JProfilerBenchmarkRunner(TargetProject project) {
        this(project, new BenchmarkConfig());
    }

    /**
     * Runs all registered benchmarks and returns results.
     */
    public List<BenchmarkResult> runBenchmarks() throws IOException, InterruptedException {
        results.clear();
        
        // Warmup
        if (config.warmupIterations() > 0) {
            runWarmup();
        }
        
        // Actual benchmark runs
        for (int i = 0; i < config.iterations(); i++) {
            runIteration(i);
        }
        
        // Export results
        exportResults();
        
        return new ArrayList<>(results);
    }

    /**
     * Registers a benchmark to run.
     */
    public void registerBenchmark(String name, Supplier<Void> benchmark) {
        config.benchmarks().put(name, benchmark);
    }

    /**
     * Registers a benchmark with setup/teardown.
     */
    public void registerBenchmark(String name, Runnable setup, Runnable benchmark, Runnable teardown) {
        config.benchmarks().put(name, () -> {
            if (setup != null) setup.run();
            try {
                benchmark.run();
            } finally {
                if (teardown != null) teardown.run();
            }
            return null;
        });
    }

    private void runWarmup() throws InterruptedException {
        log.info("{}", "[JProfilerBenchmark] Running warmup (" + config.warmupIterations() + " iterations)...");
        for (int i = 0; i < config.warmupIterations(); i++) {
            runIterationInternal();
        }
        // Force GC after warmup
        System.gc();
        Thread.sleep(1000);
    }

    private void runIteration(int iteration) throws InterruptedException {
        log.info("{}", "[JProfilerBenchmark] Running iteration " + (iteration + 1) + "/" + config.iterations());
        runIterationInternal();
        
        // Brief pause between iterations
        if (iteration < config.iterations() - 1) {
            Thread.sleep(config.delayBetweenIterationsMs());
        }
    }

    private void runIterationInternal() {
        for (Map.Entry<String, Supplier<Void>> entry : config.benchmarks().entrySet()) {
            String name = entry.getKey();
            Supplier<Void> benchmark = entry.getValue();
            
            // Run with JFR recording if enabled
            if (config.enableJFR()) {
                runWithJFR(name, benchmark);
            } else {
                runSimple(name, benchmark);
            }
        }
    }

    private void runSimple(String name, Supplier<Void> benchmark) {
        Instant start = Instant.now();
        long startMem = getUsedMemory();
        long startCpu = getCpuTime();
        
        try {
            benchmark.get();
        } catch (Exception e) {
            log.warn("{}", "[JProfilerBenchmark] Benchmark '" + name + "' failed: " + e.getMessage());
        }
        
        Instant end = Instant.now();
        long endMem = getUsedMemory();
        long endCpu = getCpuTime();
        
        results.add(new BenchmarkResult(
            name,
            Duration.between(start, end).toMillis(),
            endMem - startMem,
            endCpu - startCpu,
            getCurrentThreadCount(),
            Instant.now()
        ));
    }

    private void runWithJFR(String name, Supplier<Void> benchmark) {
        // JFR recording would require JDK Flight Recorder API
        // For now, run simple and note JFR was requested
        log.info("{}", "[JProfilerBenchmark] JFR recording requested for '" + name + "' (not fully implemented)");
        runSimple(name, benchmark);
    }

    private long getUsedMemory() {
        Runtime runtime = Runtime.getRuntime();
        return runtime.totalMemory() - runtime.freeMemory();
    }

    private long getCpuTime() {
        try {
            return java.lang.management.ManagementFactory.getThreadMXBean().getCurrentThreadCpuTime();
        } catch (Exception e) {
            return 0;
        }
    }

    private int getCurrentThreadCount() {
        return Thread.activeCount();
    }

    private void exportResults() throws IOException {
        Path outputDir = project.root().resolve("target/benchmark-results");
        Files.createDirectories(outputDir);
        
        // Export CSV
        exportCsv(outputDir.resolve("benchmark-results.csv"));
        
        // Export JSON
        exportJson(outputDir.resolve("benchmark-results.json"));
        
        // Export JProfiler-compatible format (simplified)
        exportJProfilerFormat(outputDir.resolve("benchmark.jps"));
        
        log.info("{}", "[JProfilerBenchmark] Results exported to: " + outputDir);
    }

    private void exportCsv(Path file) throws IOException {
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(file.toFile()))) {
            writer.write("name,iteration,timestamp,duration_ms,memory_delta_bytes,cpu_delta_ns,thread_count\n");
            for (int i = 0; i < results.size(); i++) {
                BenchmarkResult r = results.get(i);
                writer.write(String.format("%s,%d,%s,%d,%d,%d,%d%n",
                    escapeCsv(r.name()), i, r.timestamp(), r.durationMs(),
                    r.memoryDeltaBytes(), r.cpuDeltaNs(), r.threadCount()));
            }
        }
    }

    private void exportJson(Path file) throws IOException {
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(file.toFile()))) {
            writer.write("{\n  \"benchmarks\": [\n");
            for (int i = 0; i < results.size(); i++) {
                BenchmarkResult r = results.get(i);
                writer.write(String.format("    {\"name\":\"%s\",\"duration_ms\":%d,\"memory_delta_bytes\":%d,\"cpu_delta_ns\":%d,\"thread_count\":%d,\"timestamp\":\"%s\"}%s\n",
                    r.name(), r.durationMs(), r.memoryDeltaBytes(), r.cpuDeltaNs(), r.threadCount(), r.timestamp(),
                    i < results.size() - 1 ? "," : ""));
            }
            writer.write("  ]\n}\n");
        }
    }

    private void exportJProfilerFormat(Path file) throws IOException {
        // Simplified JProfiler session format
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(file.toFile()))) {
            writer.write("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
            writer.write("<jprofiler-session>\n");
            writer.write("  <session-info>\n");
            writer.write("    <timestamp>" + Instant.now() + "</timestamp>\n");
            writer.write("    <project>" + project.root().getFileName() + "</project>\n");
            writer.write("  </session-info>\n");
            writer.write("  <data>\n");
            for (BenchmarkResult r : results) {
                writer.write("    <measurement>\n");
                writer.write("      <name>" + escapeXml(r.name()) + "</name>\n");
                writer.write("      <duration-ms>" + r.durationMs() + "</duration-ms>\n");
                writer.write("      <memory-delta>" + r.memoryDeltaBytes() + "</memory-delta>\n");
                writer.write("      <cpu-ns>" + r.cpuDeltaNs() + "</cpu-ns>\n");
                writer.write("      <threads>" + r.threadCount() + "</threads>\n");
                writer.write("      <timestamp>" + r.timestamp() + "</timestamp>\n");
                writer.write("    </measurement>\n");
            }
            writer.write("  </data>\n");
            writer.write("</jprofiler-session>\n");
        }
    }

    private String escapeCsv(String s) {
        if (s.contains(",") || s.contains("\"") || s.contains("\n")) {
            return "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }

    private String escapeXml(String s) {
        String result = s.replace("&", "&");
        result = result.replace("<", "<");
        result = result.replace(">", ">");
        result = result.replace(Character.toString('"'), Character.toString('&') + "quot;");
        result = result.replace(Character.toString('\''), Character.toString('&') + "apos;");
        return result;
    }

    public record BenchmarkConfig(
        int iterations,                    // Number of benchmark iterations (default: 10)
        int warmupIterations,              // Warmup iterations (default: 3)
        long delayBetweenIterationsMs,     // Delay between iterations in ms (default: 500)
        boolean enableJFR,                 // Enable JFR recording (default: false)
        Map<String, Supplier<Void>> benchmarks // Registered benchmarks
    ) {
        public BenchmarkConfig() {
            this(10, 3, 500, false, new LinkedHashMap<>());
        }
    }

    public record BenchmarkResult(
        String name,
        long durationMs,
        long memoryDeltaBytes,
        long cpuDeltaNs,
        int threadCount,
        Instant timestamp
    ) {
        @com.fasterxml.jackson.annotation.JsonProperty("schemaVersion")
        public String schemaVersion() { return "2.0"; }
        public String toSummary() { return "BenchmarkResult[schemaVersion=2.0, name=" + name + ", durationMs=" + durationMs + "]"; }
    }
}
