package com.backendmcp.benchmark;

import com.backendmcp.backend.BackendAnalyzer;
import com.backendmcp.drift.DriftDetector;
import com.backendmcp.config.DriftInspectorConfig;
import com.backendmcp.vaadin.VaadinAnalyzer;
import com.backendmcp.vaadin.UserFlowAnalyzer;
import com.backendmcp.drift.DriftReport;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class PerformanceBenchmarkTest {

    private static final Path BENCHMARK_DIR = Path.of("target/benchmark-project");

    @Test
    void benchmarkBackendAnalyzer() throws IOException {
        if (!Files.exists(BENCHMARK_DIR)) {
            System.out.println("Benchmark project not found, skipping");
            return;
        }

        Path backendDir = BENCHMARK_DIR.resolve("backend");
        
        Runtime runtime = Runtime.getRuntime();
        runtime.gc();
        long memBefore = runtime.totalMemory() - runtime.freeMemory();
        
        Instant start = Instant.now();
        BackendAnalyzer analyzer = new BackendAnalyzer(backendDir);
        var model = analyzer.analyze(backendDir);
        Duration elapsed = Duration.between(start, Instant.now());
        
        runtime.gc();
        long memAfter = runtime.totalMemory() - runtime.freeMemory();
        
        System.out.println("=== BackendAnalyzer Benchmark ===");
        System.out.println("Time: " + elapsed.toMillis() + " ms");
        System.out.println("Memory used: " + (memAfter - memBefore) / 1024 / 1024 + " MB");
        System.out.println("Endpoints: " + model.endpoints().size());
        System.out.println("Services: " + model.serviceMethods().size());
        System.out.println("Entities: " + model.entityFields().size());
        System.out.println("DTOs: " + model.dtos().size());
        System.out.println("Enums: " + model.enums().size());
        
        assertTrue(elapsed.toMillis() < 30000, "Should complete within 30 seconds");
        assertTrue((memAfter - memBefore) < 2 * 1024 * 1024 * 1024, "Should use less than 2GB");
    }

    @Test
    void benchmarkVaadinAnalyzer() throws IOException {
        if (!Files.exists(BENCHMARK_DIR)) {
            System.out.println("Benchmark project not found, skipping");
            return;
        }

        Path vaadinDir = BENCHMARK_DIR.resolve("vaadin");
        
        Runtime runtime = Runtime.getRuntime();
        runtime.gc();
        long memBefore = runtime.totalMemory() - runtime.freeMemory();
        
        Instant start = Instant.now();
        VaadinAnalyzer analyzer = new VaadinAnalyzer();
        var model = analyzer.analyze(vaadinDir);
        Duration elapsed = Duration.between(start, Instant.now());
        
        runtime.gc();
        long memAfter = runtime.totalMemory() - runtime.freeMemory();
        
        System.out.println("=== VaadinAnalyzer Benchmark ===");
        System.out.println("Time: " + elapsed.toMillis() + " ms");
        System.out.println("Memory used: " + (memAfter - memBefore) / 1024 / 1024 + " MB");
        System.out.println("Views: " + model.views().size());
        System.out.println("Components: " + model.components().size());
        System.out.println("Binders: " + model.binders().size());
        System.out.println("Grids: " + model.grids().size());
        
        assertTrue(elapsed.toMillis() < 30000, "Should complete within 30 seconds");
        assertTrue((memAfter - memBefore) < 2 * 1024 * 1024 * 1024, "Should use less than 2GB");
    }

    @Test
    void benchmarkUserFlowAnalyzer() throws IOException {
        if (!Files.exists(BENCHMARK_DIR)) {
            System.out.println("Benchmark project not found, skipping");
            return;
        }

        Path vaadinDir = BENCHMARK_DIR.resolve("vaadin");
        
        Runtime runtime = Runtime.getRuntime();
        runtime.gc();
        long memBefore = runtime.totalMemory() - runtime.freeMemory();
        
        Instant start = Instant.now();
        UserFlowAnalyzer analyzer = new UserFlowAnalyzer();
        var report = analyzer.analyze(vaadinDir);
        Duration elapsed = Duration.between(start, Instant.now());
        
        runtime.gc();
        long memAfter = runtime.totalMemory() - runtime.freeMemory();
        
        System.out.println("=== UserFlowAnalyzer Benchmark ===");
        System.out.println("Time: " + elapsed.toMillis() + " ms");
        System.out.println("Memory used: " + (memAfter - memBefore) / 1024 / 1024 + " MB");
        System.out.println("Nodes: " + report.getTotalNodes());
        System.out.println("Edges: " + report.getTotalEdges());
        
        assertTrue(elapsed.toMillis() < 30000, "Should complete within 30 seconds");
        assertTrue((memAfter - memBefore) < 2 * 1024 * 1024 * 1024, "Should use less than 2GB");
    }

    @Test
    void benchmarkFullDriftDetection() throws IOException {
        if (!Files.exists(BENCHMARK_DIR)) {
            System.out.println("Benchmark project not found, skipping");
            return;
        }

        Path backendDir = BENCHMARK_DIR.resolve("backend");
        Path vaadinDir = BENCHMARK_DIR.resolve("vaadin");
        
        Runtime runtime = Runtime.getRuntime();
        runtime.gc();
        long memBefore = runtime.totalMemory() - runtime.freeMemory();
        
        Instant start = Instant.now();
        DriftDetector detector = new DriftDetector(com.backendmcp.config.DriftInspectorConfig.defaults());
        DriftReport report = detector.detect(backendDir, vaadinDir);
        Duration elapsed = Duration.between(start, Instant.now());
        
        runtime.gc();
        long memAfter = runtime.totalMemory() - runtime.freeMemory();
        
        System.out.println("=== Full DriftDetector Benchmark ===");
        System.out.println("Time: " + elapsed.toMillis() + " ms");
        System.out.println("Memory used: " + (memAfter - memBefore) / 1024 / 1024 + " MB");
        System.out.println("Orphaned bindings: " + report.orphanedVaadinBindings().size());
        System.out.println("Missing UI features: " + report.missingUiForBackendFeatures().size());
        System.out.println("Structural issues: " + report.structuralIssues().size());
        
        assertTrue(elapsed.toMillis() < 60000, "Should complete within 60 seconds");
        assertTrue((memAfter - memBefore) < 2 * 1024 * 1024 * 1024, "Should use less than 2GB");
    }
}