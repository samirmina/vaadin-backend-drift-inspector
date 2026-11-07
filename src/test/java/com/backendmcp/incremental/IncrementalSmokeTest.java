package com.backendmcp.incremental;
import com.backendmcp.model.DriftReport;

import com.backendmcp.config.DriftInspectorConfig;
import com.backendmcp.drift.DriftDetector;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class IncrementalSmokeTest {

    @Test
    void testIncrementalFirstRun(@TempDir Path tempDir) throws Exception {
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

        Files.writeString(vaadinDir.resolve("UserView.java"), """
            package test;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            @Route("users")
            public class UserView extends VerticalLayout {}
            """);

        DriftInspectorConfig config = DriftInspectorConfig.defaults();
        try (IncrementalAnalyzer analyzer = new IncrementalAnalyzer(cacheDir, config)) {
            DriftReport report1 = analyzer.analyzeIncremental(backendDir, vaadinDir);
            assertNotNull(report1);
        }

        // Cache should be created as MapDB database file
        assertTrue(Files.exists(cacheDir.resolve("incremental-cache.db")));
    }

    @Test
    void testIncrementalNoChanges(@TempDir Path tempDir) throws Exception {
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

        Files.writeString(vaadinDir.resolve("UserView.java"), """
            package test;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            @Route("users")
            public class UserView extends VerticalLayout {}
            """);

        DriftInspectorConfig config = DriftInspectorConfig.defaults();
        
        try (IncrementalAnalyzer analyzer = new IncrementalAnalyzer(cacheDir, config)) {
            DriftReport report1 = analyzer.analyzeIncremental(backendDir, vaadinDir);
            
            // Second run with same analyzer instance (simulating no changes)
            DriftReport report2 = analyzer.analyzeIncremental(backendDir, vaadinDir);
            assertNotNull(report2);
        }
    }

    @Test
    void testIncrementalWithChanges(@TempDir Path tempDir) throws Exception {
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

        Files.writeString(vaadinDir.resolve("UserView.java"), """
            package test;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            @Route("users")
            public class UserView extends VerticalLayout {}
            """);

        DriftInspectorConfig config = DriftInspectorConfig.defaults();
        try (IncrementalAnalyzer analyzer = new IncrementalAnalyzer(cacheDir, config)) {
            analyzer.analyzeIncremental(backendDir, vaadinDir);

            // Modify a file
            Files.writeString(backendDir.resolve("User.java"), """
                package test;
                import jakarta.persistence.*;
                import lombok.Data;
                @Entity @Data
                public class User { @Id @GeneratedValue private Long id; private String name; private String email; }
                """);

            // Second run - should detect change
            DriftReport report2 = analyzer.analyzeIncremental(backendDir, vaadinDir);
            assertNotNull(report2);
        }
    }

    @Test
    void testCacheFileStructure(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Path cacheDir = tempDir.resolve(".drift-cache");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);

        Files.writeString(backendDir.resolve("User.java"), "package test; public class User {}");

        DriftInspectorConfig config = DriftInspectorConfig.defaults();
        try (IncrementalAnalyzer analyzer = new IncrementalAnalyzer(cacheDir, config)) {
            analyzer.analyzeIncremental(backendDir, vaadinDir);
        }

        // Check MapDB database file exists
        assertTrue(Files.exists(cacheDir.resolve("incremental-cache.db")));
    }

    @Test
    void testIncrementalVsFullReport(@TempDir Path tempDir) throws Exception {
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

        Files.writeString(vaadinDir.resolve("UserView.java"), """
            package test;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            @Route("users")
            public class UserView extends VerticalLayout {}
            """);

        DriftInspectorConfig config = DriftInspectorConfig.defaults();

        // Full analysis
        DriftDetector detector = new DriftDetector(config);
        DriftReport fullReport = detector.detect(backendDir, vaadinDir);

        // Incremental analysis
        try (IncrementalAnalyzer analyzer = new IncrementalAnalyzer(cacheDir, config)) {
            DriftReport incReport = analyzer.analyzeIncremental(backendDir, vaadinDir);

            // Both should produce valid reports
            assertNotNull(fullReport);
            assertNotNull(incReport);
        }
    }
}
