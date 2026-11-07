package com.backendmcp.drift;

import com.backendmcp.config.DriftInspectorConfig;
import com.backendmcp.drift.DriftDetector;
import com.backendmcp.drift.DriftReport;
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
        assertEquals("BINDER", report.orphanedVaadinBindings().get(0).bindingType());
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
        assertEquals("GET /api/users/{id}", report.missingUiForBackendFeatures().get(0).endpoint());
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
        Files.writeString(backendDir.resolve("HealthController.java"), "package com.example.controller; import org.springframework.web.bind.annotation*; @RestController @RequestMapping("/api/health") public class HealthController { @GetMapping public String health() { return \"UP\"; } @GetMapping(\"/count\") public long count() { return 0; } }");
        Files.writeString(vaadinDir.resolve("HealthView.java"), "package com.example.view; import com.vaadin.flow.router.Route; import com.vaadin.flow.component.orderedlayout.VerticalLayout; @Route(\"health\") public class HealthView extends VerticalLayout {}");
        
        DriftInspectorConfig config = com.backendmcp.config.ConfigLoader.load(tempDir.resolve("drift-inspector.yaml"));
        com.backendmcp.drift.DriftDetector detector = new com.backendmcp.drift.DriftDetector(config);
        com.backendmcp.drift.DriftReport report = detector.detect(tempDir.resolve("backend"), tempDir.resolve("vaadin"));
        
        assertEquals(0, report.orphanedVaadinBindings().size());
        assertEquals(0, report.missingUiForBackendFeatures().size());
    }
}