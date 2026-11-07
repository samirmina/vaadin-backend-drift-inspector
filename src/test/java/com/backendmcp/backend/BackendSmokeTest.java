package com.backendmcp.backend;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BackendSmokeTest {

    @Test
    void testControllerDetection(@TempDir Path tempDir) throws Exception {
        String javaCode = """
            package com.example.controller;
            
            import org.springframework.web.bind.annotation.*;
            import java.util.List;
            
            @RestController
            @RequestMapping("/api/users")
            public class UserController {
                
                @GetMapping
                public List<UserDTO> getAll() { return List.of(); }
                
                @GetMapping("/{id}")
                public UserDTO getById(@PathVariable Long id) { return null; }
                
                @PostMapping
                public UserDTO create(@RequestBody CreateUserRequest request) { return null; }
                
                @PutMapping("/{id}")
                public UserDTO update(@PathVariable Long id, @RequestBody UpdateUserRequest request) { return null; }
                
                @DeleteMapping("/{id}")
                public void delete(@PathVariable Long id) {}
            }
            """;
        
        Path testFile = tempDir.resolve("UserController.java");
        Files.writeString(testFile, javaCode);
        
        BackendAnalyzer analyzer = new BackendAnalyzer(tempDir);
        BackendModel model = analyzer.analyze(tempDir);
        
        assertTrue(model.endpoints().size() >= 3, "Expected at least 3 endpoints, found " + model.endpoints().size());
        assertTrue(model.endpoints().stream().anyMatch(e -> e.httpMethod().equals("GET") && e.path().equals("/api/users")));
        assertTrue(model.endpoints().stream().anyMatch(e -> e.httpMethod().equals("GET") && e.path().equals("/api/users/{id}")));
        assertTrue(model.endpoints().stream().anyMatch(e -> e.httpMethod().equals("POST") && e.path().equals("/api/users")));
    }

    @Test
    void testServiceDetection(@TempDir Path tempDir) throws Exception {
        String javaCode = """
            package com.example.service;
            
            import org.springframework.stereotype.Service;
            import java.util.List;
            
            @Service
            public class UserService {
                public List<UserDTO> findAll() { return List.of(); }
                public UserDTO findById(Long id) { return null; }
                public UserDTO create(CreateUserRequest request) { return null; }
                public void delete(Long id) {}
            }
            """;
        
        Path testFile = tempDir.resolve("UserService.java");
        Files.writeString(testFile, javaCode);
        
        BackendAnalyzer analyzer = new BackendAnalyzer(tempDir);
        BackendModel model = analyzer.analyze(tempDir);
        
        assertEquals(4, model.serviceMethods().size());
        assertTrue(model.serviceMethods().stream().anyMatch(m -> m.methodName().equals("findAll")));
        assertTrue(model.serviceMethods().stream().anyMatch(m -> m.methodName().equals("findById")));
        assertTrue(model.serviceMethods().stream().anyMatch(m -> m.methodName().equals("create")));
        assertTrue(model.serviceMethods().stream().anyMatch(m -> m.methodName().equals("delete")));
    }

    @Test
    void testEntityDetection(@TempDir Path tempDir) throws Exception {
        String javaCode = """
            package com.example.entity;
            
            import jakarta.persistence.*;
            import lombok.Data;
            
            @Entity
            @Data
            public class User {
                @Id
                @GeneratedValue
                private Long id;
                
                private String username;
                private String email;
                private String firstName;
                private String lastName;
            }
            """;
        
        Path testFile = tempDir.resolve("User.java");
        Files.writeString(testFile, javaCode);
        
        BackendAnalyzer analyzer = new BackendAnalyzer(tempDir);
        BackendModel model = analyzer.analyze(tempDir);
        
        assertEquals(5, model.entityFields().size());
        assertTrue(model.entityFields().stream().anyMatch(f -> f.fieldName().equals("id")));
        assertTrue(model.entityFields().stream().anyMatch(f -> f.fieldName().equals("username")));
        assertTrue(model.entityFields().stream().anyMatch(f -> f.fieldName().equals("email")));
    }

    @Test
    void testDTOAndEnumDetection(@TempDir Path tempDir) throws Exception {
        String javaCode = """
            package com.example.dto;
            
            import lombok.Data;
            
            @Data
            public class UserDTO {
                private Long id;
                private String username;
                private String email;
            }
            """;
        
        String enumCode = """
            package com.example.enumeration;
            
            public enum UserRole {
                ADMIN, MANAGER, USER, GUEST
            }
            """;
        
        Files.writeString(tempDir.resolve("UserDTO.java"), javaCode);
        Files.writeString(tempDir.resolve("UserRole.java"), enumCode);
        
        // Debug: list files
        System.out.println("Files in temp dir:");
        try {
            Files.walk(tempDir).filter(Files::isRegularFile).forEach(f -> System.out.println("  " + f));
        } catch (Exception e) {
            e.printStackTrace();
        }
        
        BackendAnalyzer analyzer = new BackendAnalyzer(tempDir);
        BackendModel model = analyzer.analyze(tempDir);
        
        System.out.println("DTOs found: " + model.dtos().size());
        for (var d : model.dtos()) {
            System.out.println("  " + d.className() + " fields: " + d.fields().size());
        }
        
        System.out.println("Enums found: " + model.enums().size());
        for (var e : model.enums()) {
            System.out.println("  " + e.enumClass() + " values: " + e.values());
        }
        
        assertEquals(1, model.dtos().size());
        assertEquals(3, model.dtos().get(0).fields().size());
        
        assertEquals(1, model.enums().size());
        assertEquals(4, model.enums().get(0).values().size());
    }
}
