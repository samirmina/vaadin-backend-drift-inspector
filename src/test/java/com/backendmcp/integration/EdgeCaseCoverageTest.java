package com.backendmcp.integration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EdgeCaseCoverageTest {

    private static Path cachedJar = null;

    private Path buildShadedJar() throws IOException, InterruptedException {
        if (cachedJar != null && Files.exists(cachedJar)) {
            return cachedJar;
        }
        ProcessBuilder pb = new ProcessBuilder("./mvnw", "package", "-DskipTests", "-q");
        pb.directory(new java.io.File("/mnt/d/WSL/backend-mcp"));
        Process p = pb.start();
        int exitCode = p.waitFor();
        if (exitCode != 0) {
            String err = new String(p.getErrorStream().readAllBytes());
            throw new IllegalStateException("Maven build failed: " + err);
        }
        cachedJar = Path.of("/mnt/d/WSL/backend-mcp/target/vaadin-backend-drift-inspector-1.0.0-SNAPSHOT.jar");
        return cachedJar;
    }

    private Process runCli(Path jar, List<String> args) throws IOException {
        List<String> command = new java.util.ArrayList<>(List.of("java", "-jar", jar.toString()));
        command.addAll(args);
        ProcessBuilder pb = new ProcessBuilder(command);
        // Don't redirect error stream - we want to separate stdout (JSON) from stderr (progress messages)
        return pb.start();
    }

    private String runCliAndGetOutput(Path jar, List<String> args) throws IOException, InterruptedException {
        Process p = runCli(jar, args);
        String stdout = new String(p.getInputStream().readAllBytes());
        String stderr = new String(p.getErrorStream().readAllBytes());
        int exitCode = p.waitFor();
        // Combine stdout and stderr for tests that need both
        if (exitCode != 0) {
            throw new IllegalStateException("CLI failed with exit code " + exitCode + 
                "\nSTDOUT:\n" + stdout + "\nSTDERR:\n" + stderr);
        }
        // Return combined output for convenience
        return stdout + "\n" + stderr;
    }

    @Test
    void testOutputFormatJson(@TempDir Path tempDir) throws Exception {
        Path jar = buildShadedJar();
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(vaadinDir.resolve("com/example/view"));

        Files.writeString(backendDir.resolve("com/example/controller/TestController.java"), """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            @RestController @RequestMapping("/api/test")
            public class TestController { @GetMapping public String test() { return "ok"; } }
            """);
        Files.writeString(vaadinDir.resolve("com/example/view/TestView.java"), """
            package com.example.view;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            @Route("test") public class TestView extends VerticalLayout {}
            """);

        String output = runCliAndGetOutput(jar, List.of(backendDir.toString(), vaadinDir.toString(), "-o", "json"));
        
        assertTrue(output.trim().startsWith("{"), "Output should be JSON object");
        assertTrue(output.contains("orphanedVaadinBindings"));
        assertTrue(output.contains("missingUiForBackendFeatures"));
        assertTrue(output.contains("structuralIssues"));
        assertTrue(output.contains("summary"));
    }

    @Test
    void testOutputFormatText(@TempDir Path tempDir) throws Exception {
        Path jar = buildShadedJar();
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);

        Files.writeString(backendDir.resolve("User.java"), "package test; @Entity public class User { @Id Long id; }");

        String output = runCliAndGetOutput(jar, List.of(backendDir.toString(), vaadinDir.toString(), "-o", "text"));
        
        assertTrue(output.contains("=== Drift Report ==="));
        assertTrue(output.contains("Orphaned Vaadin Bindings"));
        assertTrue(output.contains("Missing UI for Backend Features"));
    }

    @Test
    void testOutputFormatMermaid(@TempDir Path tempDir) throws Exception {
        Path jar = buildShadedJar();
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(vaadinDir.resolve("com/example/view"));

        Files.writeString(backendDir.resolve("com/example/controller/TestController.java"), """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            @RestController @RequestMapping("/api/test")
            public class TestController { @GetMapping public String test() { return "ok"; } }
            """);
        Files.writeString(vaadinDir.resolve("com/example/view/TestView.java"), """
            package com.example.view;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            @Route("test") public class TestView extends VerticalLayout {}
            """);

        String output = runCliAndGetOutput(jar, List.of(backendDir.toString(), vaadinDir.toString(), "-o", "mermaid", "--capability-map"));
        
        assertTrue(output.contains("C4Container") || output.contains("flowchart"), "Should contain Mermaid diagram");
    }

    @Test
    void testCapabilityMapFlag(@TempDir Path tempDir) throws Exception {
        Path jar = buildShadedJar();
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(backendDir.resolve("com/example/service"));
        Files.createDirectories(vaadinDir.resolve("com/example/view"));

        Files.writeString(backendDir.resolve("com/example/controller/UserController.java"), """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            import java.util.List;
            @RestController @RequestMapping("/api/users")
            public class UserController {
                private final UserService userService;
                public UserController(UserService userService) { this.userService = userService; }
                @GetMapping public List<UserDTO> getAll() { return userService.findAll(); }
            }
            """);
        Files.writeString(backendDir.resolve("com/example/service/UserService.java"), """
            package com.example.service;
            import org.springframework.stereotype.Service;
            import java.util.List;
            @Service public class UserService { public List<UserDTO> findAll() { return List.of(); } }
            """);
        Files.writeString(vaadinDir.resolve("com/example/view/UserListView.java"), """
            package com.example.view;
            import com.vaadin.flow.component.grid.Grid;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.example.dto.UserDTO;
            @Route("users") public class UserListView extends VerticalLayout {
                private final Grid<UserDTO> grid = new Grid<>(UserDTO.class);
            }
            """);

        String output = runCliAndGetOutput(jar, List.of(backendDir.toString(), vaadinDir.toString(), "--capability-map"));
        
        assertTrue(output.contains("C4Container") || output.contains("Container(") || output.contains("Component("),
            "Should generate C4/Mermaid capability map");
    }

    @Test
    void testSecurityScanFlag(@TempDir Path tempDir) throws Exception {
        Path jar = buildShadedJar();
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(vaadinDir);

        Files.writeString(backendDir.resolve("com/example/controller/UserController.java"), """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            import java.util.List;
            @RestController @RequestMapping("/api/users")
            public class UserController {
                @GetMapping public List<UserDTO> getAll() { return List.of(); }
                @PostMapping public UserDTO create(@RequestBody CreateUserRequest req) { return null; }
            }
            """);
        Files.writeString(vaadinDir.resolve("DummyView.java"), "package test; public class DummyView {}");

        String output = runCliAndGetOutput(jar, List.of(backendDir.toString(), vaadinDir.toString(), "--security-scan"));
        
        assertTrue(output.contains("Total findings:"));
        assertTrue(output.contains("Critical:") || output.contains("High:") || output.contains("Medium:") || output.contains("Low:"));
    }

    @Test
    void testNavigationFlag(@TempDir Path tempDir) throws Exception {
        Path jar = buildShadedJar();
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir.resolve("com/example/view"));

        Files.writeString(backendDir.resolve("Dummy.java"), "package test; public class Dummy {}");
        Files.writeString(vaadinDir.resolve("com/example/view/MainView.java"), """
            package com.example.view;
            import com.vaadin.flow.component.applayout.AppLayout;
            import com.vaadin.flow.component.applayout.DrawerToggle;
            import com.vaadin.flow.component.html.Anchor;
            import com.vaadin.flow.router.Route;
            @Route("main") public class MainView extends AppLayout {
                private final Anchor link = new Anchor("/dashboard", "Dashboard");
                public MainView() { addToNavbar(link); }
            }
            """);
        Files.writeString(vaadinDir.resolve("com/example/view/DashboardView.java"), """
            package com.example.view;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            @Route("dashboard") public class DashboardView extends VerticalLayout {}
            """);

        String output = runCliAndGetOutput(jar, List.of(backendDir.toString(), vaadinDir.toString(), "--navigation"));
        
        assertTrue(output.contains("Total pages:"));
        assertTrue(output.contains("Pages with navigation:"));
        assertTrue(output.contains("Total navigation components:"));
    }

    @Test
    void testAllFlagsCombined(@TempDir Path tempDir) throws Exception {
        Path jar = buildShadedJar();
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(backendDir.resolve("com/example/service"));
        Files.createDirectories(vaadinDir.resolve("com/example/view"));

        Files.writeString(backendDir.resolve("com/example/controller/UserController.java"), """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            import java.util.List;
            @RestController @RequestMapping("/api/users")
            public class UserController {
                private final UserService userService;
                public UserController(UserService userService) { this.userService = userService; }
                @GetMapping public List<UserDTO> getAll() { return userService.findAll(); }
                @PostMapping public UserDTO create(@RequestBody CreateUserRequest req) { return userService.create(req); }
            }
            """);
        Files.writeString(backendDir.resolve("com/example/service/UserService.java"), """
            package com.example.service;
            import org.springframework.stereotype.Service;
            import java.util.List;
            @Service public class UserService { public List<UserDTO> findAll() { return List.of(); } public UserDTO create(CreateUserRequest req) { return null; } }
            """);
        Files.writeString(vaadinDir.resolve("com/example/view/UserListView.java"), """
            package com.example.view;
            import com.vaadin.flow.component.grid.Grid;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.example.dto.UserDTO;
            @Route("users") public class UserListView extends VerticalLayout {
                private final Grid<UserDTO> grid = new Grid<>(UserDTO.class);
            }
            """);
        Files.writeString(vaadinDir.resolve("com/example/view/MainView.java"), """
            package com.example.view;
            import com.vaadin.flow.component.applayout.AppLayout;
            import com.vaadin.flow.component.html.Anchor;
            import com.vaadin.flow.router.Route;
            @Route("main") public class MainView extends AppLayout {
                private final Anchor link = new Anchor("/users", "Users");
                public MainView() { addToNavbar(link); }
            }
            """);

        String output = runCliAndGetOutput(jar, List.of(
            backendDir.toString(), vaadinDir.toString(),
            "-o", "json",
            "--capability-map",
            "--security-scan",
            "--navigation"
        ));
        
        assertTrue(output.trim().startsWith("{"), "Primary output should be JSON");
        assertTrue(output.contains("orphanedVaadinBindings"));
    }

    @Test
    void testLargeProjectStress(@TempDir Path tempDir) throws Exception {
        Path jar = buildShadedJar();
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(backendDir.resolve("com/example/service"));
        Files.createDirectories(backendDir.resolve("com/example/entity"));
        Files.createDirectories(vaadinDir.resolve("com/example/view"));

        // Generate 50 controllers, 50 services, 50 entities, 50 views
        for (int i = 0; i < 50; i++) {
            Files.writeString(backendDir.resolve("com/example/controller/Controller" + i + ".java"), String.format("""
                package com.example.controller;
                import org.springframework.web.bind.annotation.*;
                import java.util.List;
                @RestController @RequestMapping("/api/item%d")
                public class Controller%d {
                    private final Service%d service;
                    public Controller%d(Service%d service) { this.service = service; }
                    @GetMapping public List<ItemDTO> getAll() { return service.findAll(); }
                    @PostMapping public ItemDTO create(@RequestBody CreateRequest req) { return service.create(req); }
                }
                """, i, i, i, i, i));
            
            Files.writeString(backendDir.resolve("com/example/service/Service" + i + ".java"), String.format("""
                package com.example.service;
                import org.springframework.stereotype.Service;
                import java.util.List;
                @Service public class Service%d {
                    public List<ItemDTO> findAll() { return List.of(); }
                    public ItemDTO create(CreateRequest req) { return null; }
                }
                """, i));
            
            Files.writeString(backendDir.resolve("com/example/entity/Entity" + i + ".java"), String.format("""
                package com.example.entity;
                import jakarta.persistence.*;
                import lombok.Data;
                @Entity @Data public class Entity%d {
                    @Id @GeneratedValue private Long id;
                    private String name;
                    private String value;
                }
                """, i));
            
            Files.writeString(vaadinDir.resolve("com/example/view/View" + i + ".java"), String.format("""
                package com.example.view;
                import com.vaadin.flow.component.grid.Grid;
                import com.vaadin.flow.router.Route;
                import com.vaadin.flow.component.orderedlayout.VerticalLayout;
                import com.example.dto.ItemDTO;
                @Route("item%d") public class View%d extends VerticalLayout {
                    private final Grid<ItemDTO> grid = new Grid<>(ItemDTO.class);
                }
                """, i, i));
        }

        String output = runCliAndGetOutput(jar, List.of(
            backendDir.toString(), vaadinDir.toString(),
            "--incremental", "--cache-dir", tempDir.resolve(".drift-cache").toString(),
            "--capability-map", "--security-scan", "--navigation"
        ));
        
        assertTrue(output.contains("Total findings:"));
        assertTrue(output.contains("Total pages:"));
    }

    @Test
    void testIncrementalModeCacheReuse(@TempDir Path tempDir) throws Exception {
        Path jar = buildShadedJar();
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Path cacheDir = tempDir.resolve(".drift-cache");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);

        Files.writeString(backendDir.resolve("User.java"), """
            package test;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data public class User { @Id @GeneratedValue private Long id; private String name; }
            """);

        // First run - populate cache
        String output1 = runCliAndGetOutput(jar, List.of(
            backendDir.toString(), vaadinDir.toString(),
            "--incremental", "--cache-dir", cacheDir.toString()
        ));
        assertTrue(Files.exists(cacheDir.resolve("incremental-cache.db")));

        // Second run - should use cache (faster)
        String output2 = runCliAndGetOutput(jar, List.of(
            backendDir.toString(), vaadinDir.toString(),
            "--incremental", "--cache-dir", cacheDir.toString()
        ));
        assertTrue(output2.contains("Orphaned Vaadin Bindings"));
    }

    @Test
    void testConfigFileOverride(@TempDir Path tempDir) throws Exception {
        Path jar = buildShadedJar();
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);

        Files.writeString(backendDir.resolve("User.java"), "package test; @Entity public class User { @Id Long id; }");

        // Create custom config with exclude patterns
        Path configFile = tempDir.resolve("custom-config.yaml");
        Files.writeString(configFile, """
            exclude:
              paths:
                - "**/test/**"
            severity:
              ENTITY_FIELD: HIGH
            output:
              format: JSON
            """);

        String output = runCliAndGetOutput(jar, List.of(
            backendDir.toString(), vaadinDir.toString(),
            "-c", configFile.toString(),
            "-o", "json"
        ));
        
        assertTrue(output.trim().startsWith("{"));
    }

    @Test
    void testEmptyDirectories(@TempDir Path tempDir) throws Exception {
        Path jar = buildShadedJar();
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);

        String output = runCliAndGetOutput(jar, List.of(backendDir.toString(), vaadinDir.toString(), "-o", "json"));
        
        assertTrue(output.contains("orphanedVaadinBindings"));
        assertTrue(output.contains("missingUiForBackendFeatures"));
        assertTrue(output.contains("structuralIssues"));
    }

    @Test
    void testNonExistentPaths(@TempDir Path tempDir) throws Exception {
        Path jar = buildShadedJar();
        Path nonExistent = tempDir.resolve("nonexistent");
        
        Process p = runCli(jar, List.of(nonExistent.toString(), nonExistent.toString()));
        int exitCode = p.waitFor();
        
        // Should fail gracefully
        assertNotEquals(0, exitCode, "Should fail with non-existent paths");
    }

    @Test
    void testHelpOutput(@TempDir Path tempDir) throws Exception {
        Path jar = buildShadedJar();
        
        String output = runCliAndGetOutput(jar, List.of("--help"));
        
        assertTrue(output.contains("drift-inspector"));
        assertTrue(output.contains("--incremental"));
        assertTrue(output.contains("--capability-map"));
        assertTrue(output.contains("--security-scan"));
        assertTrue(output.contains("--navigation"));
        assertTrue(output.contains("-o") || output.contains("--output"));
        assertTrue(output.contains("-c") || output.contains("--config"));
    }

    @Test
    void testVersionOutput(@TempDir Path tempDir) throws Exception {
        Path jar = buildShadedJar();
        
        String output = runCliAndGetOutput(jar, List.of("--version"));
        
        assertTrue(output.contains("1.0.0"));
    }
}