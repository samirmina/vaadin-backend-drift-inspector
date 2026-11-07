package com.backendmcp.security;

import com.backendmcp.drift.DriftDetector;
import com.backendmcp.config.DriftInspectorConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class SecurityIntentSmokeTest {

    @Test
    void testMissingAuthorizationDetection(@TempDir Path tempDir) throws Exception {
        String controllerCode = """
            package com.example.controller;
            
            import org.springframework.web.bind.annotation.*;
            import java.util.List;
            
            @RestController
            @RequestMapping("/api/users")
            public class UserController {
                
                @GetMapping
                public List<UserDTO> getAll() { return List.of(); }
                
                @PostMapping
                public UserDTO create(@RequestBody CreateUserRequest request) { return null; }
                
                @PutMapping("/{id}")
                public UserDTO update(@PathVariable Long id, @RequestBody UpdateUserRequest request) { return null; }
                
                @DeleteMapping("/{id}")
                public void delete(@PathVariable Long id) {}
            }
            """;
        
        Files.writeString(tempDir.resolve("UserController.java"), controllerCode);
        
        SecurityIntentAnalyzer analyzer = new SecurityIntentAnalyzer(tempDir);
        SecurityIntentReport report = analyzer.analyze(tempDir);
        
        assertTrue(report.getTotalFindings() > 0);
        assertTrue(report.getHighCount() > 0);
        
        // Should detect missing @PreAuthorize on all endpoints
        long authFindings = report.getFindings().stream()
            .filter(f -> f.getCategory() == SecurityCategory.AUTHORIZATION)
            .count();
        assertTrue(authFindings >= 4, "Should detect missing auth on 4 endpoints");
    }

    @Test
    void testCsrfDetection(@TempDir Path tempDir) throws Exception {
        String controllerCode = """
            package com.example.controller;
            
            import org.springframework.web.bind.annotation.*;
            
            @RestController
            @RequestMapping("/api/users")
            public class UserController {
                
                @PostMapping
                public UserDTO create(@RequestBody CreateUserRequest request) { return null; }
                
                @PutMapping("/{id}")
                public UserDTO update(@PathVariable Long id, @RequestBody UpdateUserRequest request) { return null; }
                
                @DeleteMapping("/{id}")
                public void delete(@PathVariable Long id) {}
            }
            """;
        
        Files.writeString(tempDir.resolve("UserController.java"), controllerCode);
        
        SecurityIntentAnalyzer analyzer = new SecurityIntentAnalyzer(tempDir);
        SecurityIntentReport report = analyzer.analyze(tempDir);
        
        long csrfFindings = report.getFindings().stream()
            .filter(f -> f.getCategory() == SecurityCategory.CSRF)
            .count();
        assertTrue(csrfFindings >= 3, "Should detect missing CSRF on 3 state-changing endpoints");
    }

    @Test
    void testCorsDetection(@TempDir Path tempDir) throws Exception {
        String controllerCode = """
            package com.example.controller;
            
            import org.springframework.web.bind.annotation.*;
            
            @RestController
            @RequestMapping("/api/users")
            public class UserController {
                
                @GetMapping
                public List<UserDTO> getAll() { return List.of(); }
            }
            """;
        
        Files.writeString(tempDir.resolve("UserController.java"), controllerCode);
        
        SecurityIntentAnalyzer analyzer = new SecurityIntentAnalyzer(tempDir);
        SecurityIntentReport report = analyzer.analyze(tempDir);
        
        long corsFindings = report.getFindings().stream()
            .filter(f -> f.getCategory() == SecurityCategory.CORS)
            .count();
        assertTrue(corsFindings >= 1, "Should detect missing CORS config");
    }

    @Test
    void testSensitiveDataExposure(@TempDir Path tempDir) throws Exception {
        String controllerCode = """
            package com.example.controller;
            
            import org.springframework.web.bind.annotation.*;
            
            @RestController
            @RequestMapping("/api/auth")
            public class AuthController {
                
                @PostMapping("/login")
                public UserCredentials login(@RequestBody LoginRequest request) { return null; }
            }
            """;
        
        String dtoCode = """
            package com.example.dto;
            import lombok.Data;
            @Data public class UserCredentials {
                private String username;
                private String password;
                private String secretToken;
            }
            """;
        
        Files.writeString(tempDir.resolve("AuthController.java"), controllerCode);
        Files.writeString(tempDir.resolve("UserCredentials.java"), dtoCode);
        
        SecurityIntentAnalyzer analyzer = new SecurityIntentAnalyzer(tempDir);
        SecurityIntentReport report = analyzer.analyze(tempDir);
        
        long exposureFindings = report.getFindings().stream()
            .filter(f -> f.getCategory() == SecurityCategory.DATA_EXPOSURE)
            .count();
        assertTrue(exposureFindings >= 1, "Should detect sensitive data exposure");
        
        // Check for CRITICAL severity
        assertTrue(report.hasCriticalFindings(), "Should have CRITICAL findings for password exposure");
    }

    @Test
    void testExcludedPaths(@TempDir Path tempDir) throws Exception {
        String controllerCode = """
            package com.example.controller;
            
            import org.springframework.web.bind.annotation.*;
            
            @RestController
            @RequestMapping("/actuator")
            public class HealthController {
                
                @GetMapping("/health")
                public String health() { return "UP"; }
            }
            """;
        
        Files.writeString(tempDir.resolve("HealthController.java"), controllerCode);
        
        SecurityIntentAnalyzer analyzer = new SecurityIntentAnalyzer(tempDir);
        SecurityIntentReport report = analyzer.analyze(tempDir);
        
        // Actuator endpoints should be excluded from authorization checks
        long authFindings = report.getFindings().stream()
            .filter(f -> f.getCategory() == SecurityCategory.AUTHORIZATION
                && f.getClassName().contains("HealthController"))
            .count();
        assertEquals(0, authFindings, "Actuator endpoints should be excluded");
    }

    @Test
    void testReportSummaries(@TempDir Path tempDir) throws Exception {
        String controllerCode = """
            package com.example.controller;
            
            import org.springframework.web.bind.annotation.*;
            
            @RestController
            @RequestMapping("/api/users")
            public class UserController {
                @GetMapping public List<UserDTO> getAll() { return List.of(); }
                @PostMapping public UserDTO create(@RequestBody CreateUserRequest request) { return null; }
            }
            """;
        
        Files.writeString(tempDir.resolve("UserController.java"), controllerCode);
        
        SecurityIntentAnalyzer analyzer = new SecurityIntentAnalyzer(tempDir);
        SecurityIntentReport report = analyzer.analyze(tempDir);
        
        assertTrue(report.getTotalFindings() > 0);
        assertTrue(report.getFindingsByCategory().size() > 0);
        assertTrue(report.getFindingsBySeverity().size() > 0);
    }
}
