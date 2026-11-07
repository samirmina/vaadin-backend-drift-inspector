package com.backendmcp.drift;

import com.backendmcp.config.DriftInspectorConfig;
import com.backendmcp.model.DriftReport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class IntegrationSmokeTest {

    @Test
    void testFullAnalysisWithMatchingBackendAndVaadin(@TempDir Path tempDir) throws Exception {
        String backendCode = """
            package com.example;
            
            import jakarta.persistence.*;
            import lombok.Data;
            
            @Entity
            @Data
            public class User {
                @Id @GeneratedValue private Long id;
                private String username;
                private String email;
            }
            """;
        
        String controllerCode = """
            package com.example.controller;
            
            import org.springframework.web.bind.annotation.*;
            import java.util.List;
            
            @RestController
            @RequestMapping("/api/users")
            public class UserController {
                @GetMapping public List<UserDTO> getAll() { return List.of(); }
                @GetMapping("/{id}") public UserDTO getById(@PathVariable Long id) { return null; }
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
        
        // Vaadin view with matching fields
        String vaadinCode = """
            package com.example.view;
            
            import com.vaadin.flow.component.grid.Grid;
            import com.vaadin.flow.data.binder.Binder;
            import com.vaadin.flow.router.Route;
            import com.example.dto.UserDTO;
            
            @Route("users")
            public class UserListView extends com.vaadin.flow.component.orderedlayout.VerticalLayout {
                private final com.vaadin.flow.component.grid.Grid<UserDTO> grid = new com.vaadin.flow.component.grid.Grid<>(UserDTO.class);
                private final com.vaadin.flow.data.binder.Binder<UserDTO> binder = new com.vaadin.flow.data.binder.Binder<>(UserDTO.class);
            }
            """;
        
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir.resolve("com/example"));
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(backendDir.resolve("com/example/dto"));
        Files.createDirectories(vaadinDir.resolve("com/example/view"));
        
        Files.writeString(backendDir.resolve("com/example/User.java"), backendCode);
        Files.writeString(backendDir.resolve("com/example/controller/UserController.java"), controllerCode);
        Files.writeString(backendDir.resolve("com/example/dto/UserDTO.java"), dtoCode);
        Files.writeString(vaadinDir.resolve("com/example/view/UserListView.java"), vaadinCode);
        
        DriftDetector detector = new DriftDetector(DriftInspectorConfig.defaults());
        DriftReport report = detector.detect(backendDir, vaadinDir);
        
        // Should find no orphaned bindings (fields match)
        assertTrue(report.orphanedVaadinBindings().isEmpty());
    }

    @Test
    void testDriftDetectionWithRemovedField(@TempDir Path tempDir) throws Exception {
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
            import com.example.dto.UserDTO;
            
            @Route("user-form")
            public class UserFormView extends com.vaadin.flow.component.orderedlayout.VerticalLayout {
                private final com.vaadin.flow.data.binder.Binder<UserDTO> binder = new com.vaadin.flow.data.binder.Binder<>(UserDTO.class);
                private final com.vaadin.flow.component.textfield.TextField phoneField = new TextField("Phone");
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
        Files.createDirectories(backendDir.resolve("com/example"));
        Files.createDirectories(backendDir.resolve("com/example/dto"));
        Files.createDirectories(vaadinDir.resolve("com/example/view"));
        
        Files.writeString(backendDir.resolve("com/example/User.java"), backendCode);
        Files.writeString(vaadinDir.resolve("com/example/view/UserFormView.java"), vaadinCode);
        Files.writeString(backendDir.resolve("com/example/dto/UserDTO.java"), dtoCode);
        
        DriftDetector detector = new DriftDetector(DriftInspectorConfig.defaults());
        DriftReport report = detector.detect(backendDir, vaadinDir);
        
        // Should detect orphaned binding for phoneNumber
        assertEquals(1, report.orphanedVaadinBindings().size());
        assertEquals("BINDER", report.orphanedVaadinBindings().get(0).bindingType());
    }

    @Test
    void testFullAnalysisWithConfig(@TempDir Path tempDir) throws Exception {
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
            import com.vaadin.flow.component.grid.Grid;
            import com.vaadin.flow.router.Route;
            import com.example.dto.UserDTO;
            @Route("users")
            public class UserListView extends com.vaadin.flow.component.orderedlayout.VerticalLayout {
                private final com.vaadin.flow.component.grid.Grid<UserDTO> grid = new com.vaadin.flow.component.grid.Grid<>(UserDTO.class);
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
        Files.createDirectories(backendDir.resolve("com/example"));
        Files.createDirectories(backendDir.resolve("com/example/dto"));
        Files.createDirectories(vaadinDir.resolve("com/example/view"));
        
        Files.writeString(backendDir.resolve("com/example/User.java"), backendCode);
        Files.writeString(vaadinDir.resolve("com/example/view/UserListView.java"), vaadinCode);
        Files.writeString(backendDir.resolve("com/example/dto/UserDTO.java"), dtoCode);
        
        // Create config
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
        Path configFile = tempDir.resolve("drift-inspector.yaml");
        Files.writeString(configFile, configYaml);
        
        DriftInspectorConfig config = com.backendmcp.config.ConfigLoader.load(configFile.getParent());
        DriftDetector detector = new DriftDetector(config);
        DriftReport report = detector.detect(backendDir, vaadinDir);
        
        assertNotNull(report);
    }
}
