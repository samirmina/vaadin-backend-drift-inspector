package com.backendmcp.config;

import com.backendmcp.drift.DriftDetector;
import com.backendmcp.model.DriftReport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ConfigIntegrationTest {

    private String backendCode() {
        return """
            package com.example;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class User {
                @Id @GeneratedValue private Long id;
                private String username;
                private String email;
                private String password;
                private String version;
            }
            """;
    }

    private String controllerCode() {
        return """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            import java.util.List;
            @RestController
            @RequestMapping("/api/users")
            public class UserController {
                @GetMapping public List<UserDTO> getAll() { return List.of(); }
                @GetMapping("/{id}") public UserDTO getById(@PathVariable Long id) { return null; }
                @PostMapping public UserDTO create(@RequestBody UserDTO dto) { return null; }
                public int countUsers() { return 0; }
            }
            """;
    }

    private String dtoCode() {
        return """
            package com.example.dto;
            import lombok.Data;
            @Data public class UserDTO {
                private Long id;
                private String username;
                private String email;
            }
            """;
    }

    private String vaadinCode() {
        return """
            package com.example.view;
            import com.vaadin.flow.component.grid.Grid;
            import com.vaadin.flow.data.binder.Binder;
            import com.vaadin.flow.router.Route;
            import com.example.dto.UserDTO;
            @Route("users")
            public class UserListView extends com.vaadin.flow.component.orderedlayout.VerticalLayout {
                private final Grid<UserDTO> grid = new Grid<>(UserDTO.class);
                private final Binder<UserDTO> binder = new Binder<>(UserDTO.class);
            }
            """;
    }

    private void setupProject(@TempDir Path tempDir, String configYaml) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir.resolve("com/example"));
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(backendDir.resolve("com/example/dto"));
        Files.createDirectories(vaadinDir.resolve("com/example/view"));

        Files.writeString(backendDir.resolve("com/example/User.java"), backendCode());
        Files.writeString(backendDir.resolve("com/example/controller/UserController.java"), controllerCode());
        Files.writeString(backendDir.resolve("com/example/dto/UserDTO.java"), dtoCode());
        Files.writeString(vaadinDir.resolve("com/example/view/UserListView.java"), vaadinCode());

        if (configYaml != null) {
            Files.writeString(tempDir.resolve("drift-inspector.yaml"), configYaml);
        }
    }

    @Test
    void testExcludePathsConfig(@TempDir Path tempDir) throws Exception {
        String config = """
            exclude:
              paths:
                - "**/controller/**"
            """;
        setupProject(tempDir, config);

        DriftInspectorConfig configObj = ConfigLoader.load(tempDir.resolve("drift-inspector.yaml"));
        DriftDetector detector = new DriftDetector(configObj);
        DriftReport report = detector.detect(tempDir.resolve("backend"), tempDir.resolve("vaadin"));

        // Controller should be excluded, so no endpoints found
        assertTrue(report.orphanedVaadinBindings().isEmpty());
    }

    @Test
    void testExcludeMethodsConfig(@TempDir Path tempDir) throws Exception {
        String config = """
            exclude:
              methods:
                - "count*"
            """;
        setupProject(tempDir, config);

        DriftInspectorConfig configObj = ConfigLoader.load(tempDir.resolve("drift-inspector.yaml"));
        DriftDetector detector = new DriftDetector(configObj);
        DriftReport report = detector.detect(tempDir.resolve("backend"), tempDir.resolve("vaadin"));

        // countUsers method should be excluded
        assertTrue(report.orphanedVaadinBindings().isEmpty());
    }

    @Test
    void testExcludeFieldsConfig(@TempDir Path tempDir) throws Exception {
        String config = """
            exclude:
              fields:
                - "password"
                - "version"
            """;
        setupProject(tempDir, config);

        DriftInspectorConfig configObj = ConfigLoader.load(tempDir.resolve("drift-inspector.yaml"));
        DriftDetector detector = new DriftDetector(configObj);
        DriftReport report = detector.detect(tempDir.resolve("backend"), tempDir.resolve("vaadin"));

        // password and version fields should be excluded from drift detection
        assertTrue(report.orphanedVaadinBindings().isEmpty());
    }

    @Test
    void testSeverityConfig(@TempDir Path tempDir) throws Exception {
        String config = """
            severity:
              ENTITY_FIELD: "LOW"
              ORPHANED_BINDING: "HIGH"
            """;
        setupProject(tempDir, config);

        DriftInspectorConfig configObj = ConfigLoader.load(tempDir.resolve("drift-inspector.yaml"));
        assertEquals("LOW", configObj.severity.ENTITY_FIELD);
        assertEquals("HIGH", configObj.severity.ORPHANED_BINDING);
        assertEquals("MEDIUM", configObj.severity.SERVICE_METHOD); // default
        assertEquals("HIGH", configObj.severity.CONTROLLER_ENDPOINT); // default
    }

    @Test
    void testOutputFormatConfig(@TempDir Path tempDir) throws Exception {
        String config = """
            output:
              file: "custom-report.json"
              format: "MERMAID"
              prettyPrint: false
            """;
        setupProject(tempDir, config);

        DriftInspectorConfig configObj = ConfigLoader.load(tempDir.resolve("drift-inspector.yaml"));
        assertEquals("custom-report.json", configObj.output.file);
        assertEquals("MERMAID", configObj.output.format);
        assertFalse(configObj.output.prettyPrint);
    }

    @Test
    void testAnnotationConfig(@TempDir Path tempDir) throws Exception {
        String config = """
            annotation:
              enabled: false
            """;
        setupProject(tempDir, config);

        DriftInspectorConfig configObj = ConfigLoader.load(tempDir.resolve("drift-inspector.yaml"));
        assertFalse(configObj.annotation.enabled);
        // className should still have default value even when disabled
        assertEquals("com.backendmcp.annotation.NeedsVaadinView", configObj.annotation.className);
    }

    @Test
    void testCustomAnnotationClassName(@TempDir Path tempDir) throws Exception {
        String config = """
            annotation:
              enabled: true
              className: "com.myapp.annotations.NeedsView"
            """;
        setupProject(tempDir, config);

        DriftInspectorConfig configObj = ConfigLoader.load(tempDir.resolve("drift-inspector.yaml"));
        assertTrue(configObj.annotation.enabled);
        assertEquals("com.myapp.annotations.NeedsView", configObj.annotation.className);
    }

    @Test
    void testCaseInsensitiveSeverity(@TempDir Path tempDir) throws Exception {
        String config = """
            severity:
              ENTITY_FIELD: "low"
              ORPHANED_BINDING: "critical"
            """;
        setupProject(tempDir, config);

        DriftInspectorConfig configObj = ConfigLoader.load(tempDir.resolve("drift-inspector.yaml"));
        assertEquals("LOW", configObj.severity.ENTITY_FIELD);
        assertEquals("CRITICAL", configObj.severity.ORPHANED_BINDING);
    }

    @Test
    void testCaseInsensitiveFormat(@TempDir Path tempDir) throws Exception {
        String config = """
            output:
              format: "json"
            """;
        setupProject(tempDir, config);

        DriftInspectorConfig configObj = ConfigLoader.load(tempDir.resolve("drift-inspector.yaml"));
        assertEquals("JSON", configObj.output.format);
    }

    @Test
    void testDefaultsWhenConfigMissing(@TempDir Path tempDir) throws Exception {
        setupProject(tempDir, null);

        DriftInspectorConfig configObj = ConfigLoader.load(tempDir.resolve("drift-inspector.yaml"));
        assertEquals(6, configObj.exclude.paths.size());
        assertEquals("MEDIUM", configObj.severity.ENTITY_FIELD);
        assertEquals("CRITICAL", configObj.severity.ORPHANED_BINDING);
        assertEquals("JSON", configObj.output.format);
        assertTrue(configObj.output.prettyPrint);
        assertTrue(configObj.annotation.enabled);
    }

    @Test
    void testPartialConfigUsesDefaultsForMissing(@TempDir Path tempDir) throws Exception {
        String config = """
            exclude:
              paths:
                - "**/custom/**"
            """;
        setupProject(tempDir, config);

        DriftInspectorConfig configObj = ConfigLoader.load(tempDir.resolve("drift-inspector.yaml"));
        assertEquals(1, configObj.exclude.paths.size());
        assertEquals("**/custom/**", configObj.exclude.paths.get(0));
        // Other sections should use defaults
        assertEquals("MEDIUM", configObj.severity.ENTITY_FIELD);
        assertEquals("JSON", configObj.output.format);
    }
}