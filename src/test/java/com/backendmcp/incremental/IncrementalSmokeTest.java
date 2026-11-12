package com.backendmcp.incremental;

import com.backendmcp.config.DriftInspectorConfig;
import com.backendmcp.drift.DriftDetector;
import com.backendmcp.model.DriftReport;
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

            Files.writeString(backendDir.resolve("User.java"), """
                package test;
                import jakarta.persistence.*;
                import lombok.Data;
                @Entity @Data
                public class User { @Id @GeneratedValue private Long id; private String name; private String email; }
                """);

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

        DriftDetector detector = new DriftDetector(config);
        DriftReport fullReport = detector.detect(backendDir, vaadinDir);

        try (IncrementalAnalyzer analyzer = new IncrementalAnalyzer(cacheDir, config)) {
            DriftReport incReport = analyzer.analyzeIncremental(backendDir, vaadinDir);
            assertNotNull(fullReport);
            assertNotNull(incReport);
        }
    }
}