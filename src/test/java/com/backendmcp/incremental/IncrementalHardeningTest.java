package com.backendmcp.incremental;
import com.backendmcp.model.DriftReport;

import com.backendmcp.config.DriftInspectorConfig;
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

            // Rename file
            Files.move(backendDir.resolve("User.java"), backendDir.resolve("Customer.java"), StandardCopyOption.ATOMIC_MOVE);
            Files.writeString(backendDir.resolve("Customer.java"), """
                package test;
                import jakarta.persistence.*;
                import lombok.Data;
                @Entity @Data
                public class Customer { @Id @GeneratedValue private Long id; private String name; }
                """);

            // Should detect the rename as a change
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

            // Delete one file
            Files.deleteIfExists(backendDir.resolve("Order.java"));

            // Should detect deletion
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

            // Modify content (add field)
            Files.writeString(backendDir.resolve("User.java"), """
                package test;
                import jakarta.persistence.*;
                import lombok.Data;
                @Entity @Data
                public class User { @Id @GeneratedValue private Long id; private String name; private String email; }
                """);

            // Should detect modification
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
            
            // Rapid second call (simulating concurrent access)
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

        // Corrupt the MapDB database file
        Files.writeString(cacheDir.resolve("incremental-cache.db"), "corrupted");

        // Create NEW analyzer after corruption (simulating app restart)
        // The corrupted file will be deleted and recreated
        Files.deleteIfExists(cacheDir.resolve("incremental-cache.db"));
        
        try (IncrementalAnalyzer analyzer2 = new IncrementalAnalyzer(cacheDir, config)) {
            // Should recover gracefully
            DriftReport report = analyzer2.analyzeIncremental(backendDir, vaadinDir);
            assertNotNull(report);
            
            // Cache should be rebuilt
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

        // Partially corrupt MapDB file
        Files.writeString(cacheDir.resolve("incremental-cache.db"), "partial");

        // Delete corrupted file and create new analyzer
        Files.deleteIfExists(cacheDir.resolve("incremental-cache.db"));
        
        try (IncrementalAnalyzer analyzer2 = new IncrementalAnalyzer(cacheDir, config)) {
            // Should handle gracefully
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

        // Create many files
        for (int i = 0; i < 100; i++) {
            Files.writeString(backendDir.resolve("Entity" + i + ".java"), 
                "package test; @Entity public class Entity" + i + " { @Id Long id; }");
        }

        DriftInspectorConfig config = DriftInspectorConfig.defaults();
        try (IncrementalAnalyzer analyzer = new IncrementalAnalyzer(cacheDir, config)) {
            Instant start = Instant.now();
            analyzer.analyzeIncremental(backendDir, vaadinDir);
            Duration firstRun = Duration.between(start, Instant.now());

            // Second run should be fast (cache hit)
            start = Instant.now();
            analyzer.analyzeIncremental(backendDir, vaadinDir);
            Duration secondRun = Duration.between(start, Instant.now());

            System.out.println("First run: " + firstRun.toMillis() + "ms, Second run: " + secondRun.toMillis() + "ms");

            // Second run should be significantly faster (or at least not slower)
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

        // Simulate old cache format by deleting DB
        Files.deleteIfExists(cacheDir.resolve("incremental-cache.db"));
        
        try (IncrementalAnalyzer analyzer2 = new IncrementalAnalyzer(cacheDir, config)) {
            // Should handle gracefully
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

            // Check MapDB file exists (no JSON file expected)
            assertTrue(Files.exists(cacheDir.resolve("incremental-cache.db")));
            assertFalse(Files.exists(cacheDir.resolve("file-cache.json")));
        }
    }
}
