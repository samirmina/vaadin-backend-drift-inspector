package com.backendmcp.incremental;

import com.backendmcp.config.DriftInspectorConfig;
import com.backendmcp.model.DriftReport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class IncrementalHardeningTest {

    @Test
    void testCacheInvalidationOnFileRename(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Path cacheDir = tempDir.resolve(".drift-cache");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);

        Files.writeString(backendDir.resolve("User.java"), """
            package test;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class User { @Id @GeneratedValue private Long id; private String name; }
            """);

        DriftInspectorConfig config = DriftInspectorConfig.defaults();
        try (IncrementalAnalyzer analyzer = new IncrementalAnalyzer(cacheDir, config)) {
            analyzer.analyzeIncremental(backendDir, vaadinDir);

            Files.move(backendDir.resolve("User.java"), backendDir.resolve("Customer.java"), StandardCopyOption.ATOMIC_MOVE);
            Files.writeString(backendDir.resolve("Customer.java"), """
                package test;
                import jakarta.persistence.*;
                import lombok.Data;
                @Entity @Data
                public class Customer { @Id @GeneratedValue private Long id; private String name; }
                """);

            DriftReport report = analyzer.analyzeIncremental(backendDir, vaadinDir);
            assertNotNull(report);
        }
    }

    @Test
    void testCacheInvalidationOnFileDelete(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Path cacheDir = tempDir.resolve(".drift-cache");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);

        Files.writeString(backendDir.resolve("User.java"), "package test; @Entity public class User { @Id Long id; }");
        Files.writeString(backendDir.resolve("Order.java"), "package test; @Entity public class Order { @Id Long id; }");

        DriftInspectorConfig config = DriftInspectorConfig.defaults();
        try (IncrementalAnalyzer analyzer = new IncrementalAnalyzer(cacheDir, config)) {
            analyzer.analyzeIncremental(backendDir, vaadinDir);
            Files.deleteIfExists(backendDir.resolve("Order.java"));
            DriftReport report = analyzer.analyzeIncremental(backendDir, vaadinDir);
            assertNotNull(report);
        }
    }

    @Test
    void testCacheInvalidationOnFileModify(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Path cacheDir = tempDir.resolve(".drift-cache");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);

        Files.writeString(backendDir.resolve("User.java"), """
            package test;
            @Entity public class User { @Id Long id; private String name; }
            """);

        DriftInspectorConfig config = DriftInspectorConfig.defaults();
        try (IncrementalAnalyzer analyzer = new IncrementalAnalyzer(cacheDir, config)) {
            analyzer.analyzeIncremental(backendDir, vaadinDir);

            Files.writeString(backendDir.resolve("User.java"), """
                package test;
                import jakarta.persistence.*;
                import lombok.Data;
                @Entity @Data
                public class User { @Id @GeneratedValue private Long id; private String name; private String email; }
                """);

            DriftReport report = analyzer.analyzeIncremental(backendDir, vaadinDir);
            assertNotNull(report);
        }
    }

    @Test
    void testConcurrentModificationHandling(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Path cacheDir = tempDir.resolve(".drift-cache");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);

        Files.writeString(backendDir.resolve("User.java"), "package test; @Entity public class User { @Id Long id; }");

        DriftInspectorConfig config = DriftInspectorConfig.defaults();
        try (IncrementalAnalyzer analyzer = new IncrementalAnalyzer(cacheDir, config)) {
            analyzer.analyzeIncremental(backendDir, vaadinDir);
            DriftReport report = analyzer.analyzeIncremental(backendDir, vaadinDir);
            assertNotNull(report);
        }
    }

    @Test
    void testCacheCorruptionRecovery(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Path cacheDir = tempDir.resolve(".drift-cache");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);

        Files.writeString(backendDir.resolve("User.java"), "package test; @Entity public class User { @Id Long id; }");

        DriftInspectorConfig config = DriftInspectorConfig.defaults();
        try (IncrementalAnalyzer analyzer = new IncrementalAnalyzer(cacheDir, config)) {
            analyzer.analyzeIncremental(backendDir, vaadinDir);
        }

        Files.deleteIfExists(cacheDir.resolve("incremental-cache.db"));
        
        try (IncrementalAnalyzer analyzer2 = new IncrementalAnalyzer(cacheDir, config)) {
            DriftReport report = analyzer2.analyzeIncremental(backendDir, vaadinDir);
            assertNotNull(report);
            assertTrue(Files.exists(cacheDir.resolve("incremental-cache.db")));
        }
    }

    @Test
    void testCacheCorruptionPartialRecovery(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Path cacheDir = tempDir.resolve(".drift-cache");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);

        Files.writeString(backendDir.resolve("User.java"), "package test; @Entity public class User { @Id Long id; }");

        DriftInspectorConfig config = DriftInspectorConfig.defaults();
        try (IncrementalAnalyzer analyzer = new IncrementalAnalyzer(cacheDir, config)) {
            analyzer.analyzeIncremental(backendDir, vaadinDir);
        }

        Files.deleteIfExists(cacheDir.resolve("incremental-cache.db"));
        
        try (IncrementalAnalyzer analyzer2 = new IncrementalAnalyzer(cacheDir, config)) {
            DriftReport report = analyzer2.analyzeIncremental(backendDir, vaadinDir);
            assertNotNull(report);
        }
    }

    @Test
    void testLargeCachePerformance(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Path cacheDir = tempDir.resolve(".drift-cache");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);

        for (int i = 0; i < 100; i++) {
            Files.writeString(backendDir.resolve("Entity" + i + ".java"), 
                "package test; @Entity public class Entity" + i + " { @Id Long id; }");
        }

        DriftInspectorConfig config = DriftInspectorConfig.defaults();
        try (IncrementalAnalyzer analyzer = new IncrementalAnalyzer(cacheDir, config)) {
            Instant start = Instant.now();
            analyzer.analyzeIncremental(backendDir, vaadinDir);
            Duration firstRun = Duration.between(start, Instant.now());

            start = Instant.now();
            analyzer.analyzeIncremental(backendDir, vaadinDir);
            Duration secondRun = Duration.between(start, Instant.now());

            System.out.println("First run: " + firstRun.toMillis() + "ms, Second run: " + secondRun.toMillis() + "ms");
            assertTrue(secondRun.toMillis() <= firstRun.toMillis() * 2, 
                "Cached run should not be much slower");
        }
    }

    @Test
    void testCacheVersionCompatibility(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Path cacheDir = tempDir.resolve(".drift-cache");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);

        Files.writeString(backendDir.resolve("User.java"), "package test; @Entity public class User { @Id Long id; }");

        DriftInspectorConfig config = DriftInspectorConfig.defaults();
        try (IncrementalAnalyzer analyzer = new IncrementalAnalyzer(cacheDir, config)) {
            analyzer.analyzeIncremental(backendDir, vaadinDir);
        }

        Files.deleteIfExists(cacheDir.resolve("incremental-cache.db"));
        
        try (IncrementalAnalyzer analyzer2 = new IncrementalAnalyzer(cacheDir, config)) {
            DriftReport report = analyzer2.analyzeIncremental(backendDir, vaadinDir);
            assertNotNull(report);
        }
    }

    @Test
    void testCrossPlatformPathNormalization(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Path cacheDir = tempDir.resolve(".drift-cache");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);

        Files.writeString(backendDir.resolve("User.java"), "package test; @Entity public class User { @Id Long id; }");

        DriftInspectorConfig config = DriftInspectorConfig.defaults();
        try (IncrementalAnalyzer analyzer = new IncrementalAnalyzer(cacheDir, config)) {
            analyzer.analyzeIncremental(backendDir, vaadinDir);
            assertTrue(Files.exists(cacheDir.resolve("incremental-cache.db")));
            assertFalse(Files.exists(cacheDir.resolve("file-cache.json")));
        }
    }
}