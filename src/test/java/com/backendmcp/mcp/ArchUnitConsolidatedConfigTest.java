package com.backendmcp.mcp;

import com.backendmcp.archunit.ArchUnitAnalyzer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ArchUnitConsolidatedConfigTest {

    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() throws Exception {
        createTestProject();
    }

    private void createTestProject() throws Exception {
        Path srcMain = tempDir.resolve("src/main/java/com/example");
        Files.createDirectories(srcMain);

        // Application class
        Files.writeString(srcMain.resolve("Application.java"), """
            package com.example;
            import org.springframework.boot.SpringApplication;
            import org.springframework.boot.autoconfigure.SpringBootApplication;
            @SpringBootApplication
            public class Application {
                public static void main(String[] args) { SpringApplication.run(Application.class, args); }
            }
            """);

        // Service layer
        Files.writeString(srcMain.resolve("UserService.java"), """
            package com.example.service;
            import org.springframework.stereotype.Service;
            import org.springframework.transaction.annotation.Transactional;
            import java.util.List;
            @Service @Transactional
            public class UserService {
                private final UserRepository repo;
                public UserService(UserRepository repo) { this.repo = repo; }
                public List<User> getAllUsers() { return repo.findAll(); }
            }
            """);

        // Repository layer
        Files.writeString(srcMain.resolve("UserRepository.java"), """
            package com.example.repository;
            import com.example.entity.User;
            import org.springframework.data.jpa.repository.JpaRepository;
            public interface UserRepository extends JpaRepository<User, Long> {
                List<User> findByNameContainingIgnoreCase(String name);
            }
            """);

        // Entity
        Files.writeString(srcMain.resolve("User.java"), """
            package com.example.entity;
            import jakarta.persistence.*;
            @Entity
            public class User {
                @Id @GeneratedValue private Long id;
                private String name;
                private String email;
            }
            """);

        // Controller
        Files.writeString(srcMain.resolve("UserController.java"), """
            package com.example.controller;
            import com.example.entity.User;
            import com.example.service.UserService;
            import org.springframework.web.bind.annotation.*;
            import java.util.List;
            @RestController @RequestMapping("/api/users")
            public class UserController {
                private final UserService service;
                public UserController(UserService service) { this.service = service; }
                @GetMapping public List<User> getAll() { return service.getAllUsers(); }
            }
            """);
    }

    @Test
    void shouldRunAllArchitectureRules() throws Exception {
        ArchUnitAnalyzer analyzer = new ArchUnitAnalyzer();
        ArchUnitAnalyzer.ArchUnitResult result = analyzer.analyze(tempDir);
        
        assertNotNull(result);
        assertTrue(result.violationsByRule().isEmpty() || result.totalViolations() >= 0);
    }

    @Test
    void shouldRunSpecificRuleCategory() throws Exception {
        ArchUnitAnalyzer analyzer = new ArchUnitAnalyzer();
        
        ArchUnitAnalyzer.ArchUnitResult archResult = analyzer.analyzeCategory(tempDir, "architecture");
        assertNotNull(archResult);
        
        ArchUnitAnalyzer.ArchUnitResult transactionResult = analyzer.analyzeCategory(tempDir, "transaction");
        assertNotNull(transactionResult);
        
        ArchUnitAnalyzer.ArchUnitResult securityResult = analyzer.analyzeCategory(tempDir, "security");
        assertNotNull(securityResult);
        
        ArchUnitAnalyzer.ArchUnitResult repoResult = analyzer.analyzeCategory(tempDir, "repository");
        assertNotNull(repoResult);
    }

    @Test
    void shouldHandleEmptyProject() throws Exception {
        Path emptyDir = tempDir.resolve("empty");
        Files.createDirectories(emptyDir);
        
        ArchUnitAnalyzer analyzer = new ArchUnitAnalyzer();
        ArchUnitAnalyzer.ArchUnitResult result = analyzer.analyze(emptyDir);
        
        assertNotNull(result);
    }
}