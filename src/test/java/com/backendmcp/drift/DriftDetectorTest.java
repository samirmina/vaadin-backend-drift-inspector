package com.backendmcp.drift;

import com.backendmcp.backend.ControllerEndpoint;
import com.backendmcp.config.DriftInspectorConfig;
import com.backendmcp.drift.DriftDetector;
import com.backendmcp.model.DriftReport;
import com.backendmcp.vaadin.VaadinView;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DriftDetectorTest {

    @Test
    void testOrphanedVaadinBindingDetection(@TempDir Path tempDir) throws Exception {
        String backendCode = """
            package com.example;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class User {
                @Id @GeneratedValue private Long id;
                private String username;
                private String email;
            }
            """;
        
        String vaadinCode = """
            package com.example.view;
            import com.vaadin.flow.data.binder.Binder;
            import com.vaadin.flow.component.textfield.TextField;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.router.Route;
            import com.example.dto.UserDTO;
            
            @Route("user-form")
            public class UserFormView extends VerticalLayout {
                private final Binder<UserDTO> binder = new Binder<>(UserDTO.class);
                private final TextField phoneField = new TextField("Phone");
                {
                    binder.bind(phoneField, "phoneNumber");
                }
            }
            """;
        
        String dtoCode = """
            package com.example.dto;
            import lombok.Data;
            @Data public class UserDTO {
                private Long id;
                private String username;
                private String email;
            }
            """;
        
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);
        Files.writeString(backendDir.resolve("User.java"), backendCode);
        Files.writeString(vaadinDir.resolve("UserFormView.java"), vaadinCode);
        Files.writeString(backendDir.resolve("UserDTO.java"), dtoCode);
        
        DriftDetector detector = new DriftDetector(DriftInspectorConfig.defaults());
        DriftReport report = detector.detect(tempDir.resolve("backend"), tempDir.resolve("vaadin"));
        
        assertEquals(1, report.orphanedVaadinBindings().size());
        assertEquals("BINDER", report.orphanedVaadinBindings().get(0).getBindingType());
    }

    @Test
    void testMissingUiForBackendFeature(@TempDir Path tempDir) throws Exception {
        String backendCode = """
            package com.example;
            import org.springframework.web.bind.annotation.*;
            import java.util.List;
            @RestController @RequestMapping("/api/users")
            public class UserController {
                @GetMapping public List<UserDTO> getAll() { return List.of(); }
                @GetMapping("/{id}") public UserDTO getById(@PathVariable Long id) { return null; }
            }
            """;
        
        String vaadinCode = """
            package com.example.view;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            @Route("users")
            public class UserListView extends VerticalLayout {}
            """;
        
        String dtoCode = """
            package com.example.dto;
            import lombok.Data;
            @Data public class UserDTO {
                private Long id;
                private String username;
                private String email;
            }
            """;
        
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);
        Files.writeString(backendDir.resolve("UserController.java"), backendCode);
        Files.writeString(vaadinDir.resolve("UserListView.java"), vaadinCode);
        Files.writeString(backendDir.resolve("UserDTO.java"), dtoCode);
        
        DriftDetector detector = new DriftDetector(DriftInspectorConfig.defaults());
        DriftReport report = detector.detect(tempDir.resolve("backend"), tempDir.resolve("vaadin"));
        
        assertEquals(1, report.missingUiForBackendFeatures().size());
        assertEquals("GET /api/users/{id}", report.missingUiForBackendFeatures().get(0).getEndpoint());
    }

    @Test
    void testExclusionPatterns(@TempDir Path tempDir) throws Exception {
        String configYaml = """
            exclude:
              paths:
                - "**/health/**"
                - "**/actuator/**"
              methods:
                - "count*"
                - "findById"
              fields:
                - "version"
                - "createdAt"
            """;
        
        String backendCode = """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            @RestController @RequestMapping("/api/health")
            public class HealthController {
                @GetMapping public String health() { return "UP"; }
                @GetMapping("/count") public long count() { return 0; }
            }
            """;
        
        String vaadinCode = """
            package com.example.view;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            @Route("health")
            public class HealthView extends VerticalLayout {}
            """;
        
        Path configFile = tempDir.resolve("drift-inspector.yaml");
        Files.writeString(configFile, configYaml);
        
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);
        Files.writeString(backendDir.resolve("HealthController.java"), "package com.example.controller; import org.springframework.web.bind.annotation.*; @RestController @RequestMapping(\"/api/health\") public class HealthController { @GetMapping public String health() { return \"UP\"; } @GetMapping(\"/count\") public long count() { return 0; } }");
        Files.writeString(vaadinDir.resolve("HealthView.java"), "package com.example.view; import com.vaadin.flow.router.Route; import com.vaadin.flow.component.orderedlayout.VerticalLayout; @Route(\"health\") public class HealthView extends VerticalLayout {}");
        
        DriftInspectorConfig config = com.backendmcp.config.ConfigLoader.load(tempDir.resolve("drift-inspector.yaml"));
        com.backendmcp.drift.DriftDetector detector = new com.backendmcp.drift.DriftDetector(config);
        com.backendmcp.model.DriftReport report = detector.detect(tempDir.resolve("backend"), tempDir.resolve("vaadin"));
        
        assertEquals(0, report.orphanedVaadinBindings().size());
        assertEquals(0, report.missingUiForBackendFeatures().size());
    }

    @Test
    void testExclusionPatternsMethodsAndFields(@TempDir Path tempDir) throws Exception {
        String configYaml = """
            exclude:
              methods:
                - "count*"
                - "findById"
              fields:
                - "version"
                - "createdAt"
            """;
        
        String backendCode = """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            @RestController @RequestMapping("/api/system")
            public class SystemController {
                @GetMapping public List<UserDTO> getAll() { return List.of(); }
                @GetMapping("/count") public long count() { return 0; }
                @GetMapping("/{id}") public UserDTO findById(@PathVariable Long id) { return null; }
                @PostMapping public UserDTO create(@RequestBody UserDTO dto) { return null; }
            }
            """;
        
        String vaadinCode = """
            package com.example.view;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            @Route("admin")
            public class AdminView extends VerticalLayout {}
            """;
        
        String dtoCode = """
            package com.example.dto;
            import lombok.Data;
            @Data public class UserDTO {
                private Long id;
                private String username;
                private String email;
                private Long version;
                private String createdAt;
            }
            """;
        
        Path configFile = tempDir.resolve("drift-inspector.yaml");
        Files.writeString(configFile, configYaml);
        
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);
        Files.writeString(backendDir.resolve("SystemController.java"), backendCode);
        Files.writeString(vaadinDir.resolve("AdminView.java"), vaadinCode);
        Files.writeString(backendDir.resolve("UserDTO.java"), dtoCode);
        
        DriftInspectorConfig config = com.backendmcp.config.ConfigLoader.load(tempDir.resolve("drift-inspector.yaml"));
        com.backendmcp.drift.DriftDetector detector = new com.backendmcp.drift.DriftDetector(config);
        com.backendmcp.model.DriftReport report = detector.detect(tempDir.resolve("backend"), tempDir.resolve("vaadin"));
        
        // count() and findById() should be excluded by method patterns
        // getAll and create should be missing (no matching views for /api/system/*)
        assertEquals(2, report.missingUiForBackendFeatures().size());
        List<String> endpoints = report.missingUiForBackendFeatures().stream()
            .map(m -> m.getEndpoint())
            .toList();
        assertTrue(endpoints.contains("GET /api/system"));
        assertTrue(endpoints.contains("POST /api/system"));
    }

    @Test
    void testPathVariableMatchingWithoutPathVariable(@TempDir Path tempDir) throws Exception {
        String backendCode = """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            import java.util.List;
            @RestController @RequestMapping("/api/users")
            public class UserController {
                @GetMapping public List<UserDTO> getAll() { return List.of(); }
                @GetMapping("/search") public List<UserDTO> search(@RequestParam String q) { return List.of(); }
            }
            """;
        
        String vaadinCode = """
            package com.example.view;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            @Route("users")
            public class UserListView extends VerticalLayout {}
            @Route("users/search")
            public class UserSearchView extends VerticalLayout {}
            """;
        
        String dtoCode = """
            package com.example.dto;
            import lombok.Data;
            @Data public class UserDTO {
                private Long id;
                private String username;
            }
            """;
        
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);
        Files.writeString(backendDir.resolve("UserController.java"), backendCode);
        Files.writeString(vaadinDir.resolve("UserListView.java"), vaadinCode);
        Files.writeString(vaadinDir.resolve("UserSearchView.java"), vaadinCode);
        Files.writeString(backendDir.resolve("UserDTO.java"), dtoCode);
        
        DriftDetector detector = new DriftDetector(DriftInspectorConfig.defaults());
        DriftReport report = detector.detect(tempDir.resolve("backend"), tempDir.resolve("vaadin"));
        
        // Both endpoints have matching views
        assertEquals(0, report.missingUiForBackendFeatures().size());
    }

    @Test
    void testPathVariableMatchingWithPathVariable(@TempDir Path tempDir) throws Exception {
        String backendCode = """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            import java.util.List;
            @RestController @RequestMapping("/api/users")
            public class UserController {
                @GetMapping public List<UserDTO> getAll() { return List.of(); }
                @GetMapping("/{id}") public UserDTO getById(@PathVariable Long id) { return null; }
            }
            """;
        
        String vaadinCode = """
            package com.example.view;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            @Route("users")
            public class UserListView extends VerticalLayout {}
            // No view for /users/{id}
            """;
        
        String dtoCode = """
            package com.example.dto;
            import lombok.Data;
            @Data public class UserDTO {
                private Long id;
                private String username;
            }
            """;
        
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);
        Files.writeString(backendDir.resolve("UserController.java"), backendCode);
        Files.writeString(vaadinDir.resolve("UserListView.java"), vaadinCode);
        Files.writeString(backendDir.resolve("UserDTO.java"), dtoCode);
        
        DriftDetector detector = new DriftDetector(DriftInspectorConfig.defaults());
        DriftReport report = detector.detect(tempDir.resolve("backend"), tempDir.resolve("vaadin"));
        
        // /users/{id} has no matching view (path variable)
        assertEquals(1, report.missingUiForBackendFeatures().size());
        assertEquals("GET /api/users/{id}", report.missingUiForBackendFeatures().get(0).getEndpoint());
    }

    @Test
    void testStructuralIssueEmptyGrid(@TempDir Path tempDir) throws Exception {
        String backendCode = """
            package com.example;
            import lombok.Data;
            @Data public class UserDTO {
                private Long id;
                private String username;
            }
            """;
        
        String vaadinCode = """
            package com.example.view;
            import com.vaadin.flow.component.grid.Grid;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            
            @Route("users")
            public class UserView extends VerticalLayout {
                private final Grid<UserDTO> grid = new Grid<>(UserDTO.class);
            }
            """;
        
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);
        Files.writeString(backendDir.resolve("UserDTO.java"), backendCode);
        Files.writeString(vaadinDir.resolve("UserView.java"), vaadinCode);
        
        DriftDetector detector = new DriftDetector(DriftInspectorConfig.defaults());
        DriftReport report = detector.detect(tempDir.resolve("backend"), tempDir.resolve("vaadin"));
        
        // Empty grid should generate structural issue
        assertEquals(1, report.structuralIssues().size());
        assertEquals("EMPTY_GRID", report.structuralIssues().get(0).getType().name());
        assertEquals("com.example.view.UserView", report.structuralIssues().get(0).getLocation());
    }

    @Test
    void testBinderFieldCheckLoop(@TempDir Path tempDir) throws Exception {
        String backendCode = """
            package com.example;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class User {
                @Id @GeneratedValue private Long id;
                private String username;
                private String email;
            }
            """;
        
        String vaadinCode = """
            package com.example.view;
            import com.vaadin.flow.data.binder.Binder;
            import com.vaadin.flow.component.textfield.TextField;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            
            @Route("user-form")
            public class UserFormView extends VerticalLayout {
                private final Binder<User> binder = new Binder<>(User.class);
                private final TextField usernameField = new TextField("Username");
                private final TextField emailField = new TextField("Email");
                {
                    binder.bind(usernameField, "username");
                    binder.bind(emailField, "email");
                }
            }
            """;
        
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);
        Files.writeString(backendDir.resolve("User.java"), backendCode);
        Files.writeString(vaadinDir.resolve("UserFormView.java"), vaadinCode);
        
        DriftDetector detector = new DriftDetector(DriftInspectorConfig.defaults());
        DriftReport report = detector.detect(tempDir.resolve("backend"), tempDir.resolve("vaadin"));
        
        // All binder fields match backend entity fields
        assertEquals(0, report.orphanedVaadinBindings().size());
    }

    @Test
    void testNormalizedPathMatchingSuffix(@TempDir Path tempDir) throws Exception {
        String backendCode = """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            import java.util.List;
            @RestController @RequestMapping("/api/v1/users")
            public class UserController {
                @GetMapping public List<UserDTO> getAll() { return List.of(); }
            }
            """;
        
        String vaadinCode = """
            package com.example.view;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            @Route("users")
            public class UserListView extends VerticalLayout {}
            """;
        
        String dtoCode = """
            package com.example.dto;
            import lombok.Data;
            @Data public class UserDTO {
                private Long id;
                private String username;
            }
            """;
        
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);
        Files.writeString(backendDir.resolve("UserController.java"), backendCode);
        Files.writeString(vaadinDir.resolve("UserListView.java"), vaadinCode);
        Files.writeString(backendDir.resolve("UserDTO.java"), dtoCode);
        
        DriftDetector detector = new DriftDetector(DriftInspectorConfig.defaults());
        DriftReport report = detector.detect(tempDir.resolve("backend"), tempDir.resolve("vaadin"));
        
        // Normalized path /api/v1/users should match route "users" suffix
        assertEquals(0, report.missingUiForBackendFeatures().size());
    }

    @Test
    void testOrphanedBindingWithSimpleClassName(@TempDir Path tempDir) throws Exception {
        String backendCode = """
            package com.example.entity;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class User {
                @Id @GeneratedValue private Long id;
                private String username;
            }
            """;
        
        String vaadinCode = """
            package com.example.view;
            import com.vaadin.flow.data.binder.Binder;
            import com.vaadin.flow.component.textfield.TextField;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            
            @Route("user-form")
            public class UserFormView extends VerticalLayout {
                private final Binder<User> binder = new Binder<>(User.class);
                private final TextField phoneField = new TextField("Phone");
                {
                    binder.bind(phoneField, "phoneNumber");
                }
            }
            """;
        
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);
        Files.writeString(backendDir.resolve("User.java"), backendCode);
        Files.writeString(vaadinDir.resolve("UserFormView.java"), vaadinCode);
        
        DriftDetector detector = new DriftDetector(DriftInspectorConfig.defaults());
        DriftReport report = detector.detect(tempDir.resolve("backend"), tempDir.resolve("vaadin"));
        
        // Should detect orphaned binding using simple class name match
        assertEquals(1, report.orphanedVaadinBindings().size());
        assertEquals("BINDER", report.orphanedVaadinBindings().get(0).getBindingType());
    }

    @Test
    void testPathExclusionFalseBranch(@TempDir Path tempDir) throws Exception {
        String configYaml = """
            exclude:
              paths:
                - "**/actuator/**"
            """;
        
        String backendCode = """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            @RestController @RequestMapping("/api/users")
            public class UserController {
                @GetMapping public List<UserDTO> getAll() { return List.of(); }
            }
            """;
        
        String vaadinCode = """
            package com.example.view;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            @Route("users")
            public class UserListView extends VerticalLayout {}
            """;
        
        String dtoCode = """
            package com.example.dto;
            import lombok.Data;
            @Data public class UserDTO {
                private Long id;
                private String username;
            }
            """;
        
        Path configFile = tempDir.resolve("drift-inspector.yaml");
        Files.writeString(configFile, configYaml);
        
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);
        Files.writeString(backendDir.resolve("UserController.java"), backendCode);
        Files.writeString(vaadinDir.resolve("UserListView.java"), vaadinCode);
        Files.writeString(backendDir.resolve("UserDTO.java"), dtoCode);
        
        DriftInspectorConfig config = com.backendmcp.config.ConfigLoader.load(tempDir.resolve("drift-inspector.yaml"));
        com.backendmcp.drift.DriftDetector detector = new com.backendmcp.drift.DriftDetector(config);
        com.backendmcp.model.DriftReport report = detector.detect(tempDir.resolve("backend"), tempDir.resolve("vaadin"));
        
        assertEquals(0, report.missingUiForBackendFeatures().size());
    }

    @Test
    void testMethodExclusionFalseBranch(@TempDir Path tempDir) throws Exception {
        String configYaml = """
            exclude:
              methods:
                - "count*"
            """;
        
        String backendCode = """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            @RestController @RequestMapping("/api/system")
            public class SystemController {
                @GetMapping public List<UserDTO> getAll() { return List.of(); }
                @GetMapping("/count") public long count() { return 0; }
            }
            """;
        
        String vaadinCode = """
            package com.example.view;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            @Route("admin")
            public class AdminView extends VerticalLayout {}
            """;
        
        String dtoCode = """
            package com.example.dto;
            import lombok.Data;
            @Data public class UserDTO {
                private Long id;
                private String username;
            }
            """;
        
        Path configFile = tempDir.resolve("drift-inspector.yaml");
        Files.writeString(configFile, configYaml);
        
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);
        Files.writeString(backendDir.resolve("SystemController.java"), backendCode);
        Files.writeString(vaadinDir.resolve("AdminView.java"), vaadinCode);
        Files.writeString(backendDir.resolve("UserDTO.java"), dtoCode);
        
        DriftInspectorConfig config = com.backendmcp.config.ConfigLoader.load(tempDir.resolve("drift-inspector.yaml"));
        com.backendmcp.drift.DriftDetector detector = new com.backendmcp.drift.DriftDetector(config);
        com.backendmcp.model.DriftReport report = detector.detect(tempDir.resolve("backend"), tempDir.resolve("vaadin"));
        
        assertEquals(1, report.missingUiForBackendFeatures().size());
        assertEquals("GET /api/system", report.missingUiForBackendFeatures().get(0).getEndpoint());
    }

    @Test
    void testPathVariableTrueBranch(@TempDir Path tempDir) throws Exception {
        String backendCode = """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            @RestController @RequestMapping("/api/users")
            public class UserController {
                @GetMapping("/{id}") public UserDTO getById(@PathVariable Long id) { return null; }
            }
            """;
        
        String vaadinCode = """
            package com.example.view;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            @Route("users")
            public class UserListView extends VerticalLayout {}
            """;
        
        String dtoCode = """
            package com.example.dto;
            import lombok.Data;
            @Data public class UserDTO {
                private Long id;
                private String username;
            }
            """;
        
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);
        Files.writeString(backendDir.resolve("UserController.java"), backendCode);
        Files.writeString(vaadinDir.resolve("UserListView.java"), vaadinCode);
        Files.writeString(backendDir.resolve("UserDTO.java"), dtoCode);
        
        DriftDetector detector = new DriftDetector(DriftInspectorConfig.defaults());
        DriftReport report = detector.detect(tempDir.resolve("backend"), tempDir.resolve("vaadin"));
        
        assertEquals(1, report.missingUiForBackendFeatures().size());
        assertEquals("GET /api/users/{id}", report.missingUiForBackendFeatures().get(0).getEndpoint());
    }

    @Test
    void testBinderFieldsLoop(@TempDir Path tempDir) throws Exception {
        String backendCode = """
            package com.example.entity;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class User {
                @Id @GeneratedValue private Long id;
                private String username;
                private String email;
            }
            """;
        
        String vaadinCode = """
            package com.example.view;
            import com.vaadin.flow.data.binder.Binder;
            import com.vaadin.flow.component.textfield.TextField;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            
            @Route("user-form")
            public class UserFormView extends VerticalLayout {
                private final Binder<User> binder = new Binder<>(User.class);
                private final TextField usernameField = new TextField("Username");
                {
                    binder.bind(usernameField, "username");
                }
            }
            """;
        
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);
        Files.writeString(backendDir.resolve("User.java"), backendCode);
        Files.writeString(vaadinDir.resolve("UserFormView.java"), vaadinCode);
        
        DriftDetector detector = new DriftDetector(DriftInspectorConfig.defaults());
        DriftReport report = detector.detect(tempDir.resolve("backend"), tempDir.resolve("vaadin"));
        
        assertEquals(0, report.orphanedVaadinBindings().size());
    }

    @Test
    void testGridWithColumns(@TempDir Path tempDir) throws Exception {
        String backendCode = """
            package com.example;
            import lombok.Data;
            @Data public class UserDTO {
                private Long id;
                private String username;
            }
            """;
        
        String vaadinCode = """
            package com.example.view;
            import com.vaadin.flow.component.grid.Grid;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            
            @Route("users")
            public class UserView extends VerticalLayout {
                private final Grid<UserDTO> grid = new Grid<>(UserDTO.class);
                {
                    grid.addColumn(UserDTO::getUsername).setHeader("Username");
                }
            }
            """;
        
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);
        Files.writeString(backendDir.resolve("UserDTO.java"), backendCode);
        Files.writeString(vaadinDir.resolve("UserView.java"), vaadinCode);
        
        DriftDetector detector = new DriftDetector(DriftInspectorConfig.defaults());
        DriftReport report = detector.detect(tempDir.resolve("backend"), tempDir.resolve("vaadin"));
        
        assertEquals(0, report.structuralIssues().size());
    }

    @Test
    void testExactPathMatch(@TempDir Path tempDir) throws Exception {
        // Test exact path match branch: v.routePath().equals(endpoint.path()) = true
        String backendCode = """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            import java.util.List;
            @RestController @RequestMapping("/api/users")
            public class UserController {
                @GetMapping public List<UserDTO> getAll() { return List.of(); }
            }
            """;
        
        String vaadinCode = """
            package com.example.view;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            @Route("/api/users")
            public class UserListView extends VerticalLayout {}
            """;
        
        String dtoCode = """
            package com.example.dto;
            import lombok.Data;
            @Data public class UserDTO {
                private Long id;
                private String username;
            }
            """;
        
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);
        Files.writeString(backendDir.resolve("UserController.java"), backendCode);
        Files.writeString(vaadinDir.resolve("UserListView.java"), vaadinCode);
        Files.writeString(backendDir.resolve("UserDTO.java"), dtoCode);
        
        DriftDetector detector = new DriftDetector(DriftInspectorConfig.defaults());
        DriftReport report = detector.detect(tempDir.resolve("backend"), tempDir.resolve("vaadin"));
        
        // Exact path match
        assertEquals(0, report.missingUiForBackendFeatures().size());
    }

    @Test
    void testNormalizedPathEqualsMatch(@TempDir Path tempDir) throws Exception {
        // Test normalized path equals match: v.routePath().equals(normalizedPath) = true
        String backendCode = """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            import java.util.List;
            @RestController @RequestMapping("/api/v1/users")
            public class UserController {
                @GetMapping public List<UserDTO> getAll() { return List.of(); }
            }
            """;
        
        String vaadinCode = """
            package com.example.view;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            @Route("/api/v1/users")
            public class UserListView extends VerticalLayout {}
            """;
        
        String dtoCode = """
            package com.example.dto;
            import lombok.Data;
            @Data public class UserDTO {
                private Long id;
                private String username;
            }
            """;
        
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);
        Files.writeString(backendDir.resolve("UserController.java"), backendCode);
        Files.writeString(vaadinDir.resolve("UserListView.java"), vaadinCode);
        Files.writeString(backendDir.resolve("UserDTO.java"), dtoCode);
        
        DriftDetector detector = new DriftDetector(DriftInspectorConfig.defaults());
        DriftReport report = detector.detect(tempDir.resolve("backend"), tempDir.resolve("vaadin"));
        
        // Normalized path equals match
        assertEquals(0, report.missingUiForBackendFeatures().size());
    }

    @Test
    void testBinderFieldsLoopInStructuralIssues(@TempDir Path tempDir) throws Exception {
        // Test the binder fields loop in findStructuralIssues (line 148)
        String backendCode = """
            package com.example.entity;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class User {
                @Id @GeneratedValue private Long id;
                private String username;
                private String email;
            }
            """;
        
        String vaadinCode = """
            package com.example.view;
            import com.vaadin.flow.data.binder.Binder;
            import com.vaadin.flow.component.textfield.TextField;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            
            @Route("user-form")
            public class UserFormView extends VerticalLayout {
                private final Binder<User> binder = new Binder<>(User.class);
                private final TextField usernameField = new TextField("Username");
                {
                    binder.bind(usernameField, "username");
                }
            }
            """;
        
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);
        Files.writeString(backendDir.resolve("User.java"), backendCode);
        Files.writeString(vaadinDir.resolve("UserFormView.java"), vaadinCode);
        
        DriftDetector detector = new DriftDetector(DriftInspectorConfig.defaults());
        DriftReport report = detector.detect(tempDir.resolve("backend"), tempDir.resolve("vaadin"));
        
        // View has binder field, loop executes
        assertEquals(0, report.orphanedVaadinBindings().size());
        // No structural issues since we don't check binder fields in structural issues yet
        assertEquals(0, report.structuralIssues().size());
    }

    @Test
    void testOrphanedBindingWithUnknownBeanType(@TempDir Path tempDir) throws Exception {
        String backendCode = """
            package com.example.entity;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class User {
                @Id @GeneratedValue private Long id;
                private String username;
            }
            """;
        
        String vaadinCode = """
            package com.example.view;
            import com.vaadin.flow.data.binder.Binder;
            import com.vaadin.flow.component.textfield.TextField;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            
            @Route("user-form")
            public class UserFormView extends VerticalLayout {
                private final Binder<UnknownDTO> binder = new Binder<>(UnknownDTO.class);
                private final TextField field = new TextField("Field");
                {
                    binder.bind(field, "someField");
                }
            }
            """;
        
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);
        Files.writeString(backendDir.resolve("User.java"), backendCode);
        Files.writeString(vaadinDir.resolve("UserFormView.java"), vaadinCode);
        
        DriftDetector detector = new DriftDetector(DriftInspectorConfig.defaults());
        DriftReport report = detector.detect(tempDir.resolve("backend"), tempDir.resolve("vaadin"));
        
        assertEquals(0, report.orphanedVaadinBindings().size());
    }

    @Test
    void testOrphanedBindingWithMatchingField(@TempDir Path tempDir) throws Exception {
        String backendCode = """
            package com.example.entity;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class User {
                @Id @GeneratedValue private Long id;
                private String username;
                private String email;
            }
            """;
        
        String vaadinCode = """
            package com.example.view;
            import com.vaadin.flow.data.binder.Binder;
            import com.vaadin.flow.component.textfield.TextField;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            
            @Route("user-form")
            public class UserFormView extends VerticalLayout {
                private final Binder<User> binder = new Binder<>(User.class);
                private final TextField usernameField = new TextField("Username");
                private final TextField emailField = new TextField("Email");
                {
                    binder.bind(usernameField, "username");
                    binder.bind(emailField, "email");
                }
            }
            """;
        
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);
        Files.writeString(backendDir.resolve("User.java"), backendCode);
        Files.writeString(vaadinDir.resolve("UserFormView.java"), vaadinCode);
        
        DriftDetector detector = new DriftDetector(DriftInspectorConfig.defaults());
        DriftReport report = detector.detect(tempDir.resolve("backend"), tempDir.resolve("vaadin"));
        
        assertEquals(0, report.orphanedVaadinBindings().size());
    }

    @Test
    void testOrphanedBindingWithEmptyFieldName(@TempDir Path tempDir) throws Exception {
        String backendCode = """
            package com.example.entity;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class User {
                @Id @GeneratedValue private Long id;
                private String username;
            }
            """;
        
        String vaadinCode = """
            package com.example.view;
            import com.vaadin.flow.data.binder.Binder;
            import com.vaadin.flow.component.textfield.TextField;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            
            @Route("user-form")
            public class UserFormView extends VerticalLayout {
                private final Binder<User> binder = new Binder<>(User.class);
                private final TextField field = new TextField();
                {
                    binder.bind(field, "");
                }
            }
            """;
        
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);
        Files.writeString(backendDir.resolve("User.java"), backendCode);
        Files.writeString(vaadinDir.resolve("UserFormView.java"), vaadinCode);
        
        DriftDetector detector = new DriftDetector(DriftInspectorConfig.defaults());
        DriftReport report = detector.detect(tempDir.resolve("backend"), tempDir.resolve("vaadin"));
        
        assertEquals(0, report.orphanedVaadinBindings().size());
    }

    @Test
    void testViewMatchingAllBranchesFalse(@TempDir Path tempDir) throws Exception {
        // Test view matching lambda where all conditions are false
        String backendCode = """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            import java.util.List;
            @RestController @RequestMapping("/api/completely-different")
            public class DifferentController {
                @GetMapping public List<UserDTO> getAll() { return List.of(); }
            }
            """;
        
        String vaadinCode = """
            package com.example.view;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            @Route("users")
            public class UserListView extends VerticalLayout {}
            """;
        
        String dtoCode = """
            package com.example.dto;
            import lombok.Data;
            @Data public class UserDTO {
                private Long id;
                private String username;
            }
            """;
        
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);
        Files.writeString(backendDir.resolve("DifferentController.java"), backendCode);
        Files.writeString(vaadinDir.resolve("UserListView.java"), vaadinCode);
        Files.writeString(backendDir.resolve("UserDTO.java"), dtoCode);
        
        DriftDetector detector = new DriftDetector(DriftInspectorConfig.defaults());
        DriftReport report = detector.detect(tempDir.resolve("backend"), tempDir.resolve("vaadin"));
        
        // No view matches /api/completely-different
        assertEquals(1, report.missingUiForBackendFeatures().size());
        assertEquals("GET /api/completely-different", report.missingUiForBackendFeatures().get(0).getEndpoint());
    }

    @Test
    void testOrphanedBindingWithEmptyBinder(@TempDir Path tempDir) throws Exception {
        String backendCode = """
            package com.example.entity;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class User {
                @Id @GeneratedValue private Long id;
                private String username;
            }
            """;
        
        String vaadinCode = """
            package com.example.view;
            import com.vaadin.flow.data.binder.Binder;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            
            @Route("user-form")
            public class UserFormView extends VerticalLayout {
                private final Binder<User> binder = new Binder<>(User.class);
            }
            """;
        
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);
        Files.writeString(backendDir.resolve("User.java"), backendCode);
        Files.writeString(vaadinDir.resolve("UserFormView.java"), vaadinCode);
        
        DriftDetector detector = new DriftDetector(DriftInspectorConfig.defaults());
        DriftReport report = detector.detect(tempDir.resolve("backend"), tempDir.resolve("vaadin"));
        
        assertEquals(0, report.orphanedVaadinBindings().size());
    }

    @Test
    void testSimpleClassNameEntity(@TempDir Path tempDir) throws Exception {
        // Test entity with simple class name (no package) - covers contains(".") false branch
        String backendCode = """
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class User {
                @Id @GeneratedValue private Long id;
                private String username;
            }
            """;
        
        String vaadinCode = """
            import com.vaadin.flow.data.binder.Binder;
            import com.vaadin.flow.component.textfield.TextField;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            
            @Route("user-form")
            public class UserFormView extends VerticalLayout {
                private final Binder<User> binder = new Binder<>(User.class);
                private final TextField field = new TextField("Field");
                {
                    binder.bind(field, "unknownField");
                }
            }
            """;
        
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);
        Files.writeString(backendDir.resolve("User.java"), backendCode);
        Files.writeString(vaadinDir.resolve("UserFormView.java"), vaadinCode);
        
        DriftDetector detector = new DriftDetector(DriftInspectorConfig.defaults());
        DriftReport report = detector.detect(tempDir.resolve("backend"), tempDir.resolve("vaadin"));
        
        // Should detect orphaned binding using simple class name
        assertEquals(1, report.orphanedVaadinBindings().size());
    }

    @Test
    void testSimpleClassNameDTO(@TempDir Path tempDir) throws Exception {
        // Test DTO with simple class name (no package) - covers contains(".") false branch
        String backendCode = """
            import lombok.Data;
            @Data public class UserDTO {
                private Long id;
                private String username;
            }
            """;
        
        String vaadinCode = """
            import com.vaadin.flow.data.binder.Binder;
            import com.vaadin.flow.component.textfield.TextField;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            
            @Route("user-form")
            public class UserFormView extends VerticalLayout {
                private final Binder<UserDTO> binder = new Binder<>(UserDTO.class);
                private final TextField field = new TextField("Field");
                {
                    binder.bind(field, "unknownField");
                }
            }
            """;
        
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);
        Files.writeString(backendDir.resolve("UserDTO.java"), backendCode);
        Files.writeString(vaadinDir.resolve("UserFormView.java"), vaadinCode);
        
        DriftDetector detector = new DriftDetector(DriftInspectorConfig.defaults());
        DriftReport report = detector.detect(tempDir.resolve("backend"), tempDir.resolve("vaadin"));
        
        // Should detect orphaned binding using simple class name
        assertEquals(1, report.orphanedVaadinBindings().size());
    }

    @Test
    void testSimpleClassNameBinder(@TempDir Path tempDir) throws Exception {
        // Test binder with simple class name (no package) - covers beanType.contains(".") false branch
        String backendCode = """
            package com.example.entity;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class User {
                @Id @GeneratedValue private Long id;
                private String username;
            }
            """;
        
        String vaadinCode = """
            import com.vaadin.flow.data.binder.Binder;
            import com.vaadin.flow.component.textfield.TextField;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            
            @Route("user-form")
            public class UserFormView extends VerticalLayout {
                private final Binder<User> binder = new Binder<>(User.class);
                private final TextField field = new TextField("Field");
                {
                    binder.bind(field, "unknownField");
                }
            }
            """;
        
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);
        Files.writeString(backendDir.resolve("User.java"), backendCode);
        Files.writeString(vaadinDir.resolve("UserFormView.java"), vaadinCode);
        
        DriftDetector detector = new DriftDetector(DriftInspectorConfig.defaults());
        DriftReport report = detector.detect(tempDir.resolve("backend"), tempDir.resolve("vaadin"));
        
        // Should detect orphaned binding using simple class name match
        assertEquals(1, report.orphanedVaadinBindings().size());
    }

    @Test
    void testExactPathMatchWithPathVariable(@TempDir Path tempDir) throws Exception {
        String backendCode = """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            @RestController @RequestMapping("/api/users")
            public class UserController {
                @GetMapping("/{id}") public UserDTO getById(@PathVariable Long id) { return null; }
            }
            """;
        
        String vaadinCode = """
            package com.example.view;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            @Route("/api/users/{id}")
            public class UserDetailView extends VerticalLayout {}
            """;
        
        String dtoCode = """
            package com.example.dto;
            import lombok.Data;
            @Data public class UserDTO {
                private Long id;
                private String username;
            }
            """;
        
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);
        Files.writeString(backendDir.resolve("UserController.java"), backendCode);
        Files.writeString(vaadinDir.resolve("UserDetailView.java"), vaadinCode);
        Files.writeString(backendDir.resolve("UserDTO.java"), dtoCode);
        
        DriftDetector detector = new DriftDetector(DriftInspectorConfig.defaults());
        DriftReport report = detector.detect(tempDir.resolve("backend"), tempDir.resolve("vaadin"));
        
        assertEquals(0, report.missingUiForBackendFeatures().size());
    }

    @Test
    void testOrphanedBindingWithNoMatchingBackendFields(@TempDir Path tempDir) throws Exception {
        // Test the branch where backendFields is null (line 88 in DriftDetector)
        // This happens when binder's bean type doesn't match any backend entity/DTO
        String backendCode = """
            package com.example.entity;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class User {
                @Id @GeneratedValue private Long id;
                private String username;
            }
            """;
        
        String vaadinCode = """
            package com.example.view;
            import com.vaadin.flow.data.binder.Binder;
            import com.vaadin.flow.component.textfield.TextField;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            
            @Route("user-form")
            public class UserFormView extends VerticalLayout {
                private final Binder<CompletelyUnknownDTO> binder = new Binder<>(CompletelyUnknownDTO.class);
                private final TextField field = new TextField("Field");
                {
                    binder.bind(field, "someField");
                }
            }
            """;
        
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);
        Files.writeString(backendDir.resolve("User.java"), backendCode);
        Files.writeString(vaadinDir.resolve("UserFormView.java"), vaadinCode);
        
        DriftDetector detector = new DriftDetector(DriftInspectorConfig.defaults());
        DriftReport report = detector.detect(tempDir.resolve("backend"), tempDir.resolve("vaadin"));
        
        // Should not crash and should not report orphaned bindings for unknown types
        assertEquals(0, report.orphanedVaadinBindings().size());
    }

    @Test
    void testNormalizedPathEndsWithMatch(@TempDir Path tempDir) throws Exception {
        // Test the normalizedPath.endsWith(v.routePath()) branch (line 129 in DriftDetector)
        // This is triggered when:
        // 1. Endpoint has no path variable (hasPathVariable = false)
        // 2. Normalized path doesn't equal route path exactly
        // 3. But normalized path ENDS WITH the route path
        String backendCode = """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            import java.util.List;
            @RestController @RequestMapping("/api/v1/admin/users")
            public class AdminUserController {
                @GetMapping public List<UserDTO> getAll() { return List.of(); }
            }
            """;
        
        String vaadinCode = """
            package com.example.view;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            @Route("admin/users")
            public class AdminUserListView extends VerticalLayout {}
            """;
        
        String dtoCode = """
            package com.example.dto;
            import lombok.Data;
            @Data public class UserDTO {
                private Long id;
                private String username;
            }
            """;
        
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);
        Files.writeString(backendDir.resolve("AdminUserController.java"), backendCode);
        Files.writeString(vaadinDir.resolve("AdminUserListView.java"), vaadinCode);
        Files.writeString(backendDir.resolve("UserDTO.java"), dtoCode);
        
        DriftDetector detector = new DriftDetector(DriftInspectorConfig.defaults());
        DriftReport report = detector.detect(tempDir.resolve("backend"), tempDir.resolve("vaadin"));
        
        // Normalized path /api/v1/admin/users ends with route path admin/users
        assertEquals(0, report.missingUiForBackendFeatures().size());
    }

    @Test
    void testNormalizedPathAllConditionsFalse(@TempDir Path tempDir) throws Exception {
        // Test normalizedPath.endsWith(v.routePath()) = false branch (line 131)
        // hasPathVariable=false, exact match=false, suffix match=false
        String backendCode = """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            import java.util.List;
            @RestController @RequestMapping("/api/orders")
            public class OrderController {
                @GetMapping public List<OrderDTO> getAll() { return List.of(); }
            }
            """;
        
        String vaadinCode = """
            package com.example.view;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            @Route("users")  // Different route - no match
            public class UserListView extends VerticalLayout {}
            """;
        
        String dtoCode = """
            package com.example.dto;
            import lombok.Data;
            @Data public class OrderDTO {
                private Long id;
                private String orderNumber;
            }
            """;
        
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);
        Files.writeString(backendDir.resolve("OrderController.java"), backendCode);
        Files.writeString(vaadinDir.resolve("UserListView.java"), vaadinCode);
        Files.writeString(backendDir.resolve("OrderDTO.java"), dtoCode);
        
        DriftDetector detector = new DriftDetector(DriftInspectorConfig.defaults());
        DriftReport report = detector.detect(tempDir.resolve("backend"), tempDir.resolve("vaadin"));
        
        // No view matches /api/orders (exact or suffix)
        assertEquals(1, report.missingUiForBackendFeatures().size());
        assertEquals("GET /api/orders", report.missingUiForBackendFeatures().get(0).getEndpoint());
    }

    @Test
    void testExtractSimpleNameWithNull() {
        DriftDetector detector = new DriftDetector(DriftInspectorConfig.defaults());
        assertNull(detector.extractSimpleName(null));
    }

    @Test
    void testExtractSimpleNameWithSimpleClass() {
        DriftDetector detector = new DriftDetector(DriftInspectorConfig.defaults());
        assertEquals("User", detector.extractSimpleName("User"));
    }

    @Test
    void testExtractSimpleNameWithFullyQualifiedClass() {
        DriftDetector detector = new DriftDetector(DriftInspectorConfig.defaults());
        assertEquals("User", detector.extractSimpleName("com.example.entity.User"));
    }

    @Test
    void testMatchesViewWithHasPathVariableTrue() {
        DriftDetector detector = new DriftDetector(DriftInspectorConfig.defaults());
        ControllerEndpoint endpoint = new ControllerEndpoint("com.example.UserController", "getUser", "GET", "/api/users/{id}", "UserDTO", List.of(), List.of(), List.of(), null);
        VaadinView view = new VaadinView("com.example.view.UserView", "users", List.of(), List.of(), List.of(), List.of());
        
        // When hasPathVariable=true, normalized path matching is skipped
        boolean result = detector.matchesView(endpoint, view, true, "/api/users");
        assertFalse(result); // Exact match fails, normalized path matching skipped
    }

    @Test
    void testMatchesViewWithHasPathVariableFalseExactMatch() {
        DriftDetector detector = new DriftDetector(DriftInspectorConfig.defaults());
        ControllerEndpoint endpoint = new ControllerEndpoint("com.example.UserController", "getUser", "GET", "/api/users", "UserDTO", List.of(), List.of(), List.of(), null);
        VaadinView view = new VaadinView("com.example.view.UserView", "/api/users", List.of(), List.of(), List.of(), List.of());
        
        // Exact match on full path
        boolean result = detector.matchesView(endpoint, view, false, "/api/users");
        assertTrue(result);
    }

    @Test
    void testMatchesViewWithHasPathVariableFalseSuffixMatch() {
        DriftDetector detector = new DriftDetector(DriftInspectorConfig.defaults());
        ControllerEndpoint endpoint = new ControllerEndpoint("com.example.UserController", "getUser", "GET", "/api/v1/users", "UserDTO", List.of(), List.of(), List.of(), null);
        VaadinView view = new VaadinView("com.example.view.UserView", "users", List.of(), List.of(), List.of(), List.of());
        
        // Suffix match: normalizedPath ends with routePath
        boolean result = detector.matchesView(endpoint, view, false, "/api/v1/users");
        assertTrue(result);
    }

    @Test
    void testMatchesViewWithHasPathVariableFalseNoMatch() {
        DriftDetector detector = new DriftDetector(DriftInspectorConfig.defaults());
        ControllerEndpoint endpoint = new ControllerEndpoint("com.example.UserController", "getUser", "GET", "/api/orders", "OrderDTO", List.of(), List.of(), List.of(), null);
        VaadinView view = new VaadinView("com.example.view.UserView", "users", List.of(), List.of(), List.of(), List.of());
        
        // No match: exact fails, suffix fails
        boolean result = detector.matchesView(endpoint, view, false, "/api/orders");
        assertFalse(result);
    }
}