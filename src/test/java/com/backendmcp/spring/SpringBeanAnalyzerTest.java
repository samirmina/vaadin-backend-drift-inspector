package com.backendmcp.spring;

import com.backendmcp.backend.BackendModel;
import com.backendmcp.backend.ControllerEndpoint;
import com.backendmcp.backend.RepositoryMethod;
import com.backendmcp.backend.ServiceMethod;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SpringBeanAnalyzerTest {

    @TempDir
    Path tempDir;

    private SpringBeanAnalyzer analyzer;

    @BeforeEach
    void setUp() throws Exception {
        createTestProject();
        analyzer = new SpringBeanAnalyzer(tempDir);
    }

    private void createTestProject() throws Exception {
        // Create Spring Boot project structure
        Path srcMain = tempDir.resolve("src/main/java/com/example");
        Files.createDirectories(srcMain);

        // TestApplication
        Files.writeString(srcMain.resolve("TestApplication.java"), """
            package com.example;
            import org.springframework.boot.SpringApplication;
            import org.springframework.boot.autoconfigure.SpringBootApplication;
            @SpringBootApplication
            public class TestApplication {
                public static void main(String[] args) { SpringApplication.run(TestApplication.class, args); }
            }
            """);

        // User entity
        Files.writeString(srcMain.resolve("User.java"), """
            package com.example;
            import jakarta.persistence.*;
            @Entity
            public class User {
                @Id @GeneratedValue private Long id;
                private String name;
                private String email;
            }
            """);

        // UserRepository
        Files.writeString(srcMain.resolve("UserRepository.java"), """
            package com.example;
            import org.springframework.data.jpa.repository.JpaRepository;
            public interface UserRepository extends JpaRepository<User, Long> {
                List<User> findByNameContainingIgnoreCase(String name);
            }
            """);

        // UserService
        Files.writeString(srcMain.resolve("UserService.java"), """
            package com.example;
            import org.springframework.stereotype.Service;
            import org.springframework.transaction.annotation.Transactional;
            import java.util.List;
            @Service @Transactional
            public class UserService {
                private final UserRepository repo;
                public UserService(UserRepository repo) { this.repo = repo; }
                public List<User> getAllUsers() { return repo.findAll(); }
                public User createUser(User u) { return repo.save(u); }
            }
            """);

        // EmailService
        Files.writeString(srcMain.resolve("EmailService.java"), """
            package com.example;
            import org.springframework.stereotype.Service;
            @Service
            public class EmailService {
                public void sendWelcomeEmail(String email) { System.out.println("Email to: " + email); }
            }
            """);

        // UserController
        Files.writeString(srcMain.resolve("UserController.java"), """
            package com.example;
            import org.springframework.web.bind.annotation.*;
            import java.util.List;
            @RestController @RequestMapping("/api/users")
            public class UserController {
                private final UserService service;
                public UserController(UserService service) { this.service = service; }
                @GetMapping public List<User> getAll() { return service.getAllUsers(); }
                @PostMapping public User create(@RequestBody User u) { return service.createUser(u); }
                @GetMapping("/{id}") public User get(@PathVariable Long id) { return service.getAllUsers().get(0); }
            }
            """);

        // AppConfig
        Files.writeString(srcMain.resolve("AppConfig.java"), """
            package com.example;
            import org.springframework.context.annotation.*;
            @Configuration
            public class AppConfig {
                @Bean public String appName() { return "Test"; }
            }
            """);
    }

    @Test
    void shouldFindAllSpringBeans() {
        SpringBeanAnalyzer.SpringBeanAnalysis analysis = analyzer.analyzeSpringBeans(tempDir, true, false);

        assertNotNull(analysis.beans());
        assertFalse(analysis.beans().isEmpty());

        // Check for expected bean types
        boolean hasService = analysis.beans().stream().anyMatch(b -> b.type().equals("Service"));
        boolean hasRepository = analysis.beans().stream().anyMatch(b -> b.type().equals("Repository"));
        boolean hasConfig = analysis.beans().stream().anyMatch(b -> b.type().equals("Configuration Bean"));

        assertTrue(hasService, "Should find @Service beans");
        assertTrue(hasRepository, "Should find @Repository beans");
        assertTrue(hasConfig, "Should find @Configuration @Bean methods");
    }

    @Test
    void shouldExtractBeanDependencies() {
        SpringBeanAnalyzer.SpringBeanAnalysis analysis = analyzer.analyzeSpringBeans(tempDir, true, false);

        // UserService depends on UserRepository (via constructor injection)
        SpringBeanAnalyzer.SpringBean userServiceBean = analysis.beans().stream()
            .filter(b -> b.className().contains("UserService"))
            .findFirst().orElseThrow();

        // Bean names are decapitalized (e.g., userRepository)
        assertTrue(userServiceBean.dependencies().stream()
            .anyMatch(d -> d.contains("userRepository")),
            "UserService should have userRepository dependency");
    }

    @Test
    void shouldFindAllEndpoints() {
        SpringBeanAnalyzer.SpringBeanAnalysis analysis = analyzer.analyzeSpringBeans(tempDir, false, false);

        assertNotNull(analysis.endpoints());
        assertFalse(analysis.endpoints().isEmpty());

        // Check for expected endpoints
        boolean hasGetAll = analysis.endpoints().stream()
            .anyMatch(e -> e.httpMethod().equals("GET") && e.path().equals("/api/users"));
        boolean hasPost = analysis.endpoints().stream()
            .anyMatch(e -> e.httpMethod().equals("POST") && e.path().equals("/api/users"));
        boolean hasGetById = analysis.endpoints().stream()
            .anyMatch(e -> e.httpMethod().equals("GET") && e.path().contains("/api/users/"));

        assertTrue(hasGetAll, "Should find GET /api/users");
        assertTrue(hasPost, "Should find POST /api/users");
        assertTrue(hasGetById, "Should find GET /api/users/{id}");
    }

    @Test
    void shouldDetectCircularDependencies() throws Exception {
        // Create a fresh temp dir for this test to avoid interference
        Path testDir = tempDir.resolve("circular-test");
        Files.createDirectories(testDir.resolve("src/main/java/com/example"));

        // Create basic Spring Boot structure
        Files.writeString(testDir.resolve("src/main/java/com/example/TestApplication.java"), """
            package com.example;
            import org.springframework.boot.SpringApplication;
            import org.springframework.boot.autoconfigure.SpringBootApplication;
            @SpringBootApplication
            public class TestApplication {
                public static void main(String[] args) { SpringApplication.run(TestApplication.class, args); }
            }
            """);

        // Create circular dependency
        Path circular = testDir.resolve("src/main/java/com/example/circular");
        Files.createDirectories(circular);

        Files.writeString(circular.resolve("CircularA.java"), """
            package com.example.circular;
            import org.springframework.stereotype.Service;
            @Service
            public class CircularA {
                private final CircularB b;
                public CircularA(CircularB b) { this.b = b; }
                public String doA() { return "A->" + b.doB(); }
            }
            """);

        Files.writeString(circular.resolve("CircularB.java"), """
            package com.example.circular;
            import org.springframework.stereotype.Service;
            @Service
            public class CircularB {
                private final CircularA a;
                public CircularB(CircularA a) { this.a = a; }
                public String doB() { return "B->" + a.doA(); }
            }
            """);

        // Create a new analyzer for this test directory
        SpringBeanAnalyzer testAnalyzer = new SpringBeanAnalyzer(testDir);
        SpringBeanAnalyzer.SpringBeanAnalysis analysis = testAnalyzer.analyzeSpringBeans(testDir, true, true);

        assertNotNull(analysis.cycles());
        assertFalse(analysis.cycles().isEmpty(), "Should detect circular dependency");
        
        // Verify cycle contains both beans (bean names are decapitalized)
        boolean foundCycle = analysis.cycles().stream()
            .anyMatch(cycle -> cycle.stream().anyMatch(s -> s.contains("circularA")) &&
                                  cycle.stream().anyMatch(s -> s.contains("circularB")));
        assertTrue(foundCycle, "Cycle should include both circularA and circularB");
    }

    @Test
    void shouldGroupEndpointsByController() {
        SpringBeanAnalyzer.SpringBeanAnalysis analysis = analyzer.analyzeSpringBeans(tempDir, false, false);

        // Manually group
        var grouped = analysis.endpoints().stream()
            .collect(java.util.stream.Collectors.groupingBy(
                SpringBeanAnalyzer.SpringEndpoint::controllerClass));

        assertTrue(grouped.containsKey("com.example.UserController"));
        assertEquals(3, grouped.get("com.example.UserController").size());
    }
}