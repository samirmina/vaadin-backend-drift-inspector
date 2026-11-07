package com.backendmcp.benchmark;

import com.backendmcp.backend.BackendAnalyzer;
import com.backendmcp.drift.DriftDetector;
import com.backendmcp.config.DriftInspectorConfig;
import com.backendmcp.vaadin.VaadinAnalyzer;
import com.backendmcp.vaadin.UserFlowAnalyzer;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class PerformanceBenchmarkTest {

    private static final Path BENCHMARK_DIR = Path.of("target/benchmark-project");

    private static void gcAndWait() {
        Runtime.getRuntime().gc();
        try { Thread.sleep(100); } catch (InterruptedException ignored) {}
    }

    private static long measureMemDelta(Runnable work) {
        gcAndWait();
        long before = Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory();
        work.run();
        gcAndWait();
        long after = Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory();
        return after - before;
    }

    @Test
    void benchmarkBackendAnalyzer() throws IOException {
        if (!Files.exists(BENCHMARK_DIR)) return;

        Path backendDir = BENCHMARK_DIR.resolve("backend");
        
        Instant start = Instant.now();
        long memDelta = measureMemDelta(() -> {
            BackendAnalyzer analyzer = new BackendAnalyzer(backendDir);
            analyzer.analyze(backendDir);
        });
        Duration elapsed = Duration.between(start, Instant.now());
        
        System.out.println("=== BackendAnalyzer Benchmark ===");
        System.out.println("Time: " + elapsed.toMillis() + " ms");
        System.out.println("Memory delta: " + memDelta / 1024 / 1024 + " MB");
        
        assertTrue(elapsed.toMillis() < 30000, "Should complete within 30 seconds");
        assertTrue(memDelta < 500 * 1024 * 1024, "Memory growth < 500MB (was " + memDelta / 1024 / 1024 + " MB)");
    }

    @Test
    void benchmarkVaadinAnalyzer() throws IOException {
        if (!Files.exists(BENCHMARK_DIR)) return;

        Path vaadinDir = BENCHMARK_DIR.resolve("vaadin");
        
        Instant start = Instant.now();
        long memDelta = measureMemDelta(() -> {
            VaadinAnalyzer analyzer = new VaadinAnalyzer();
            analyzer.analyze(vaadinDir);
        });
        Duration elapsed = Duration.between(start, Instant.now());
        
        System.out.println("=== VaadinAnalyzer Benchmark ===");
        System.out.println("Time: " + elapsed.toMillis() + " ms");
        System.out.println("Memory delta: " + memDelta / 1024 / 1024 + " MB");
        
        assertTrue(elapsed.toMillis() < 30000, "Should complete within 30 seconds");
        assertTrue(memDelta < 500 * 1024 * 1024, "Memory growth < 500MB (was " + memDelta / 1024 / 1024 + " MB)");
    }

    @Test
    void benchmarkUserFlowAnalyzer() throws IOException {
        if (!Files.exists(BENCHMARK_DIR)) return;

        Path vaadinDir = BENCHMARK_DIR.resolve("vaadin");
        
        Instant start = Instant.now();
        long memDelta = measureMemDelta(() -> {
            UserFlowAnalyzer analyzer = new UserFlowAnalyzer();
            analyzer.analyze(vaadinDir);
        });
        Duration elapsed = Duration.between(start, Instant.now());
        
        System.out.println("=== UserFlowAnalyzer Benchmark ===");
        System.out.println("Time: " + elapsed.toMillis() + " ms");
        System.out.println("Memory delta: " + memDelta / 1024 / 1024 + " MB");
        
        assertTrue(elapsed.toMillis() < 30000, "Should complete within 30 seconds");
        assertTrue(memDelta < 500 * 1024 * 1024, "Memory growth < 500MB (was " + memDelta / 1024 / 1024 + " MB)");
    }

    @Test
    void benchmarkFullDriftDetection() throws IOException {
        if (!Files.exists(BENCHMARK_DIR)) return;

        Path backendDir = BENCHMARK_DIR.resolve("backend");
        Path vaadinDir = BENCHMARK_DIR.resolve("vaadin");
        
        Instant start = Instant.now();
        long memDelta = measureMemDelta(() -> {
            DriftDetector detector = new DriftDetector(DriftInspectorConfig.defaults());
            detector.detect(backendDir, vaadinDir);
        });
        Duration elapsed = Duration.between(start, Instant.now());
        
        System.out.println("=== Full DriftDetector Benchmark ===");
        System.out.println("Time: " + elapsed.toMillis() + " ms");
        System.out.println("Memory delta: " + memDelta / 1024 / 1024 + " MB");
        
        assertTrue(elapsed.toMillis() < 60000, "Should complete within 60 seconds");
        assertTrue(memDelta < 500 * 1024 * 1024, "Memory growth < 500MB (was " + memDelta / 1024 / 1024 + " MB)");
    }
}
