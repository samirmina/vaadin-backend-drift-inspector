package com.backendmcp.capability;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class CapabilityMapSmokeTest {

    @Test
    void testCapabilityMapGeneration(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(backendDir.resolve("com/example/service"));
        Files.createDirectories(backendDir.resolve("com/example/entity"));
        Files.createDirectories(vaadinDir.resolve("com/example/view"));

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

        Files.writeString(backendDir.resolve("com/example/service/UserService.java"), """
            package com.example.service;
            import org.springframework.stereotype.Service;
            import java.util.List;
            @Service
            public class UserService {
                public List<UserDTO> findAll() { return List.of(); }
                public UserDTO findById(Long id) { return null; }
            }
            """);

        Files.writeString(backendDir.resolve("com/example/entity/User.java"), """
            package com.example.entity;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class User {
                @Id @GeneratedValue private Long id;
                private String username;
                private String email;
            }
            """);

        Files.writeString(vaadinDir.resolve("com/example/view/UserListView.java"), """
            package com.example.view;
            import com.vaadin.flow.component.grid.Grid;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.example.dto.UserDTO;
            @Route("users")
            public class UserListView extends VerticalLayout {
                private final Grid<UserDTO> grid = new Grid<>(UserDTO.class);
            }
            """);

        CapabilityMapAnalyzer analyzer = new CapabilityMapAnalyzer(backendDir, vaadinDir);
        CapabilityMapReport report = analyzer.analyze(backendDir, vaadinDir);

        assertEquals(4, report.containers().size());
        assertTrue(report.getTotalComponents() >= 4);
        assertTrue(report.getTotalRelationships() > 0);

        Set<String> containerNames = report.containers().stream().map(C4Container::name).collect(Collectors.toSet());
        assertTrue(containerNames.contains("Web Application"));
        assertTrue(containerNames.contains("REST API"));
        assertTrue(containerNames.contains("Service Layer"));
        assertTrue(containerNames.contains("Database"));
    }

    @Test
    void testC4MermaidGeneration(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(backendDir.resolve("com/example/service"));
        Files.createDirectories(vaadinDir.resolve("com/example/view"));

        Files.writeString(backendDir.resolve("com/example/controller/TestController.java"), """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            @RestController @RequestMapping("/api/test")
            public class TestController {
                private final TestService testService;
                public TestController(TestService testService) { this.testService = testService; }
                @GetMapping public String test() { return testService.doWork(); }
            }
            """);

        Files.writeString(backendDir.resolve("com/example/service/TestService.java"), """
            package com.example.service;
            import org.springframework.stereotype.Service;
            @Service
            public class TestService {
                public String doWork() { return "ok"; }
            }
            """);

        Files.writeString(vaadinDir.resolve("com/example/view/TestView.java"), """
            package com.example.view;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            @Route("test")
            public class TestView extends VerticalLayout {}
            """);

        CapabilityMapAnalyzer analyzer = new CapabilityMapAnalyzer(backendDir, vaadinDir);
        CapabilityMapReport report = analyzer.analyze(backendDir, vaadinDir);

        String mermaid = analyzer.toC4Mermaid(report);
        
        assertTrue(mermaid.contains("C4Container"));
        assertTrue(mermaid.contains("Container("));
        assertTrue(mermaid.contains("Component("));
        assertTrue(mermaid.contains("Rel("));
    }

    @Test
    void testDrawioDiagramGeneration(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);

        Files.writeString(backendDir.resolve("TestController.java"), """
            package test;
            import org.springframework.web.bind.annotation.*;
            @RestController @RequestMapping("/api/test")
            public class TestController { @GetMapping public String test() { return "ok"; } }
            """);

        CapabilityMapAnalyzer analyzer = new CapabilityMapAnalyzer(backendDir, vaadinDir);
        CapabilityMapReport report = analyzer.analyze(backendDir, vaadinDir);
        
        analyzer.generateDrawioDiagram(report);
    }
}