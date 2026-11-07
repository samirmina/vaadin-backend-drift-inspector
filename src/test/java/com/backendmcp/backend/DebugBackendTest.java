package com.backendmcp.backend;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class DebugBackendTest {

    @Test
    void debugControllerDetection(@TempDir Path tempDir) throws Exception {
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
        
        System.out.println("Endpoints found: " + model.endpoints().size());
        for (var e : model.endpoints()) {
            System.out.println("  " + e.httpMethod() + " " + e.path() + " -> " + e.returnType());
        }
        
        assertTrue(model.endpoints().size() >= 3);
    }

    @Test
    void debugDTOAndEnumDetection(@TempDir Path tempDir) throws Exception {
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
        
        BackendAnalyzer analyzer = new BackendAnalyzer(tempDir);
        BackendModel model = analyzer.analyze(tempDir);
        
        System.out.println("DTOs found: " + model.dtos().size());
        for (var d : model.dtos()) {
            System.out.println("  " + d.className() + " fields: " + d.fields().size());
            for (var f : d.fields()) {
                System.out.println("    " + f.name() + ": " + f.type());
            }
        }
        
        System.out.println("Enums found: " + model.enums().size());
        for (var e : model.enums()) {
            System.out.println("  " + e.enumClass() + " values: " + e.values());
        }
        
        assertEquals(1, model.dtos().size());
        assertEquals(1, model.enums().size());
    }
}
