package com.backendmcp.benchmark;

import com.backendmcp.archunit.ArchUnitAnalyzer;
import com.backendmcp.analysis.OpenApiAnalyzer;
import com.backendmcp.analysis.OpenApiDriftAnalyzer;
import com.backendmcp.backend.BackendAnalyzer;
import com.backendmcp.config.ConfigLoader;
import com.backendmcp.config.DriftInspectorConfig;
import com.backendmcp.dataflow.DataFlowAnalyzer;
import com.backendmcp.drift.DriftDetector;
import com.backendmcp.security.SecurityIntentAnalyzer;
import com.backendmcp.vaadin.VaadinAnalyzer;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Benchmarks backend-mcp analyzers by running each multiple times and measuring
 * execution time. Helps identify performance bottlenecks in large codebases.
 */
public final class BenchmarkAnalyzer {

    private BenchmarkAnalyzer() {}

    /**
     * Timing result for a single analyzer.
     */
    public static class AnalyzerTiming {
        public final String analyzer;
        public final int iterations;
        public final long minMs;
        public final long maxMs;
        public final long avgMs;
        public final long totalMs;
        public final List<Long> timings;

        public AnalyzerTiming(String analyzer, int iterations, List<Long> timings) {
            this.analyzer = analyzer;
            this.iterations = iterations;
            this.timings = timings;
            long min = Long.MAX_VALUE;
            long max = 0;
            long total = 0;
            for (long t : timings) {
                if (t < min) min = t;
                if (t > max) max = t;
                total += t;
            }
            this.minMs = min;
            this.maxMs = max;
            this.totalMs = total;
            this.avgMs = iterations > 0 ? total / iterations : 0;
        }

        public Map<String, Object> toMap() {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("analyzer", analyzer);
            result.put("iterations", iterations);
            result.put("minMs", minMs);
            result.put("maxMs", maxMs);
            result.put("avgMs", avgMs);
            result.put("totalMs", totalMs);
            result.put("timingsMs", timings);
            return result;
        }
    }

    /**
     * Complete benchmark result.
     */
    public static class BenchmarkResult {
        public final String schemaVersion;
        public final long totalDurationMs;
        public final List<AnalyzerTiming> analyzerResults;

        public BenchmarkResult(long totalDurationMs, List<AnalyzerTiming> analyzerResults) {
            this("2.0", totalDurationMs, analyzerResults);
        }

        public BenchmarkResult(String schemaVersion, long totalDurationMs, List<AnalyzerTiming> analyzerResults) {
            this.schemaVersion = (schemaVersion == null || schemaVersion.isBlank()) ? "2.0" : schemaVersion;
            this.totalDurationMs = totalDurationMs;
            this.analyzerResults = analyzerResults == null ? List.of() : analyzerResults;
        }

        @com.fasterxml.jackson.annotation.JsonProperty("schemaVersion")
        public String schemaVersion() { return schemaVersion; }

        public String toSummary() {
            return "BenchmarkResult[schemaVersion=" + schemaVersion + ", analyzers=" + analyzerResults.size() + ", totalDurationMs=" + totalDurationMs + "]";
        }

        public Map<String, Object> toMap() {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("schemaVersion", schemaVersion);
            result.put("totalDurationMs", totalDurationMs);
            List<Map<String, Object>> analyzerMaps = new ArrayList<>();
            for (AnalyzerTiming t : analyzerResults) {
                analyzerMaps.add(t.toMap());
            }
            result.put("analyzers", analyzerMaps);
            return result;
        }
    }

    /**
     * Runs each analyzer for the given number of iterations and measures
     * execution time.
     */
    public static BenchmarkResult benchmark(Path backendRoot, Path vaadinRoot, int iterations) {
        long startTotal = System.currentTimeMillis();
        List<AnalyzerTiming> results = new ArrayList<>();

        DriftInspectorConfig config = DriftInspectorConfig.defaults();

        // Benchmark BackendAnalyzer
        results.add(benchmarkAnalyzer("backend", () -> {
            BackendAnalyzer ba = new BackendAnalyzer(backendRoot);
            ba.analyze(backendRoot);
        }, iterations));

        // Benchmark VaadinAnalyzer (only if vaadinRoot exists)
        if (vaadinRoot != null && java.nio.file.Files.exists(vaadinRoot)) {
            results.add(benchmarkAnalyzer("vaadin", () -> {
                VaadinAnalyzer va = new VaadinAnalyzer();
                va.analyze(vaadinRoot);
            }, iterations));
        }

        // Benchmark DriftDetector (if both roots exist)
        if (vaadinRoot != null && java.nio.file.Files.exists(vaadinRoot)) {
            results.add(benchmarkAnalyzer("drift", () -> {
                DriftDetector dd = new DriftDetector(config);
                dd.detect(backendRoot, vaadinRoot);
            }, iterations));
        }

        // Benchmark SecurityIntentAnalyzer
        results.add(benchmarkAnalyzer("security", () -> {
            SecurityIntentAnalyzer sa = new SecurityIntentAnalyzer(backendRoot);
            sa.analyze(backendRoot);
        }, iterations));

        // Benchmark DataFlowAnalyzer (if both roots exist)
        if (vaadinRoot != null && java.nio.file.Files.exists(vaadinRoot)) {
            results.add(benchmarkAnalyzer("dataflow", () -> {
                DataFlowAnalyzer dfa = new DataFlowAnalyzer(backendRoot, vaadinRoot);
                dfa.analyze(backendRoot, vaadinRoot);
            }, iterations));
        }

        // Benchmark OpenApiAnalyzer
        results.add(benchmarkAnalyzer("openapi", () -> {
            OpenApiAnalyzer oa = new OpenApiAnalyzer();
            if (vaadinRoot != null) {
                oa.analyze(backendRoot, vaadinRoot);
            } else {
                oa.analyze(backendRoot);
            }
        }, iterations));

        // Benchmark ArchUnitAnalyzer
        results.add(benchmarkAnalyzer("archunit", () -> {
            ArchUnitAnalyzer aua = new ArchUnitAnalyzer();
            aua.analyze(backendRoot.getParent() != null ? backendRoot.getParent() : backendRoot);
        }, iterations));

        long totalDuration = System.currentTimeMillis() - startTotal;

        return new BenchmarkResult(totalDuration, results);
    }

    private static AnalyzerTiming benchmarkAnalyzer(String name, Runnable action, int iterations) {
        List<Long> timings = new ArrayList<>();
        // Warm-up run
        try { action.run(); } catch (Exception ignored) {}

        for (int i = 0; i < iterations; i++) {
            long start = System.currentTimeMillis();
            try {
                action.run();
            } catch (Exception ignored) {}
            timings.add(System.currentTimeMillis() - start);
        }

        return new AnalyzerTiming(name, iterations, timings);
    }
}
