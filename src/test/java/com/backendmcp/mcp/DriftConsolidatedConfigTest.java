package com.backendmcp.mcp;

import com.backendmcp.config.DriftInspectorConfig;
import com.backendmcp.config.ConfigLoader;
import com.backendmcp.drift.DriftDetector;
import com.backendmcp.incremental.IncrementalAnalyzer;
import com.backendmcp.model.DriftReport;
import com.backendmcp.platform.TargetProject;
import com.backendmcp.report.JsonReportGenerator;
import com.backendmcp.vaadin.VaadinAnalyzer;
import com.backendmcp.vaadin.VaadinModel;
import com.backendmcp.verification.CrossTierVerifier;
import com.backendmcp.verification.CrossTierVerificationReport;
import com.backendmcp.verification.DeadCodeDetector;
import com.backendmcp.verification.DeadCodeReport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class DriftConsolidatedConfigTest {

    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() throws Exception {
        createSpringBootProject();
        createVaadinProject();
    }

    private void createSpringBootProject() throws Exception {
        Path backend = tempDir.resolve("spring-project");
        Path srcMain = backend.resolve("src/main/java/com/example");
        Files.createDirectories(srcMain);
        
        // Also create entity, repository, service, controller directories
        Files.createDirectories(backend.resolve("src/main/java/com/example/entity"));
        Files.createDirectories(backend.resolve("src/main/java/com/example/repository"));
        Files.createDirectories(backend.resolve("src/main/java/com/example/service"));
        Files.createDirectories(backend.resolve("src/main/java/com/example/controller"));
        
        // Also create resources directory
        Files.createDirectories(backend.resolve("src/main/resources"));

        // Add pom.xml for build system detection
        Files.writeString(backend.resolve("pom.xml"), """
            <?xml version="1.0" encoding="UTF-8"?>
            <project xmlns="http://maven.apache.org/POM/4.0.0">
                <modelVersion>4.0.0</modelVersion>
                <groupId>com.example</groupId>
                <artifactId>test-project</artifactId>
                <version>1.0.0</version>
                <parent>
                    <groupId>org.springframework.boot</groupId>
                    <artifactId>spring-boot-starter-parent</artifactId>
                    <version>3.5.16</version>
                </parent>
                <dependencies>
                    <dependency>
                        <groupId>org.springframework.boot</groupId>
                        <artifactId>spring-boot-starter-web</artifactId>
                    </dependency>
                    <dependency>
                        <groupId>org.springframework.boot</groupId>
                        <artifactId>spring-boot-starter-data-jpa</artifactId>
                    </dependency>
                    <dependency>
                        <groupId>com.h2database</groupId>
                        <artifactId>h2</artifactId>
                        <scope>runtime</scope>
                    </dependency>
                </dependencies>
            </project>
            """);

        Files.writeString(srcMain.resolve("Application.java"), """
            package com.example;
            import org.springframework.boot.SpringApplication;
            import org.springframework.boot.autoconfigure.SpringBootApplication;
            @SpringBootApplication
            public class Application {
                public static void main(String[] args) { SpringApplication.run(Application.class, args); }
            }
            """);

        Files.writeString(backend.resolve("src/main/java/com/example/entity/User.java"), """
            package com.example.entity;
            import jakarta.persistence.*;
            @Entity
            public class User {
                @Id @GeneratedValue private Long id;
                private String name;
                private String email;
            }
            """);

        Files.writeString(backend.resolve("src/main/java/com/example/repository/UserRepository.java"), """
            package com.example.repository;
            import com.example.entity.User;
            import org.springframework.data.jpa.repository.JpaRepository;
            public interface UserRepository extends JpaRepository<User, Long> {}
            """);

        Files.writeString(backend.resolve("src/main/java/com/example/service/UserService.java"), """
            package com.example.service;
            import com.example.entity.User;
            import com.example.repository.UserRepository;
            import org.springframework.stereotype.Service;
            import java.util.List;
            @Service
            public class UserService {
                private final UserRepository repo;
                public UserService(UserRepository repo) { this.repo = repo; }
                public List<User> getAllUsers() { return repo.findAll(); }
            }
            """);

        Files.writeString(backend.resolve("src/main/java/com/example/controller/UserController.java"), """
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
                @PostMapping public User create(@RequestBody User u) { return u; }
            }
            """);

        Files.writeString(backend.resolve("src/main/resources/application.yml"), """
            spring:
              datasource:
                url: jdbc:h2:mem:testdb
              jpa:
                hibernate:
                  ddl-auto: create-drop
            """);
    }

    private void createVaadinProject() throws Exception {
        Path vaadin = tempDir.resolve("vaadin-project");
        Path srcMain = vaadin.resolve("src/main/java/com/example/view");
        Files.createDirectories(srcMain);
        
        // Also create service directory
        Files.createDirectories(vaadin.resolve("src/main/java/com/example/service"));

        Files.writeString(srcMain.resolve("MainLayout.java"), """
            package com.example.view;
            import com.vaadin.flow.component.applayout.AppLayout;
            import com.vaadin.flow.component.applayout.DrawerToggle;
            import com.vaadin.flow.component.html.H1;
            import com.vaadin.flow.component.orderedlayout.FlexComponent;
            import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.router.RouterLink;
            import com.vaadin.flow.server.auth.AnonymousAllowed;
            @AnonymousAllowed
            public class MainLayout extends AppLayout {
                public MainLayout() {
                    H1 logo = new H1("Test App");
                    HorizontalLayout header = new HorizontalLayout(new DrawerToggle(), logo);
                    header.setDefaultVerticalComponentAlignment(FlexComponent.Alignment.CENTER);
                    header.setWidthFull();
                    addToNavbar(header);
                    VerticalLayout drawer = new VerticalLayout(
                        new RouterLink("Users", UserView.class)
                    );
                    addToDrawer(drawer);
                }
            }
            """);

        Files.writeString(srcMain.resolve("UserView.java"), """
            package com.example.view;
            import com.vaadin.flow.component.button.Button;
            import com.vaadin.flow.component.grid.Grid;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.component.textfield.TextField;
            import com.vaadin.flow.data.binder.Binder;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.server.auth.AnonymousAllowed;
            import org.springframework.beans.factory.annotation.Autowired;
            @Route(value = "users", layout = MainLayout.class)
            @AnonymousAllowed
            public class UserView extends VerticalLayout {
                private final UserService userService;
                private final Grid<User> grid = new Grid<>(User.class);
                private final TextField nameFilter = new TextField("Filter by name");
                private final Binder<User> binder = new Binder<>(User.class);
                @Autowired
                public UserView(UserService userService) {
                    this.userService = userService;
                    add(nameFilter, grid);
                    grid.setColumns("id", "name", "email");
                }
            }
            """);

        Files.writeString(vaadin.resolve("src/main/java/com/example/service/UserService.java"), """
            package com.example.service;
            import org.springframework.stereotype.Service;
            import java.util.List;
            @Service
            public class UserService {
                public List<User> getAllUsers() {
                    return List.of(new User(1L, "John", "john@test.com"));
                }
            }
            """);

        Files.writeString(vaadin.resolve("src/main/java/com/example/service/User.java"), """
            package com.example.service;
            public class User {
                private Long id;
                private String name;
                private String email;
                public User() {}
                public User(Long id, String name, String email) {
                    this.id = id; this.name = name; this.email = email;
                }
                public Long getId() { return id; }
                public String getName() { return name; }
                public String getEmail() { return email; }
            }
            """);
    }

    @Test
    void analyzeDriftWithSummary() throws Exception {
        DriftInspectorConfig config = ConfigLoader.load(tempDir.resolve("spring-project").resolve("drift-inspector.yaml").toAbsolutePath().normalize());
        if (config == null) {
            // Create default config
            config = new DriftInspectorConfig();
        }
        
        DriftReport report = new DriftDetector(config).detect(
            tempDir.resolve("spring-project"), 
            tempDir.resolve("vaadin-project")
        );
        
        assertNotNull(report);
        assertNotNull(report.summary());
    }

    @Test
    void analyzeDriftIncremental() throws Exception {
        Path cacheDir = tempDir.resolve(".drift-cache");
        Files.createDirectories(cacheDir);
        
        DriftInspectorConfig config = new DriftInspectorConfig();
        
        try (IncrementalAnalyzer analyzer = new IncrementalAnalyzer(cacheDir, config)) {
            DriftReport report1 = analyzer.analyzeIncremental(
                tempDir.resolve("spring-project"), 
                tempDir.resolve("vaadin-project")
            );
            assertNotNull(report1);
            
            // Second call should use cache
            DriftReport report2 = analyzer.analyzeIncremental(
                tempDir.resolve("spring-project"), 
                tempDir.resolve("vaadin-project")
            );
            assertNotNull(report2);
        }
    }

    @Test
    void verifyCrossTier() throws Exception {
        VaadinModel vaadinModel = new VaadinAnalyzer().analyze(tempDir.resolve("vaadin-project"));
        com.backendmcp.backend.BackendModel backendModel = new com.backendmcp.backend.BackendAnalyzer(tempDir.resolve("spring-project")).analyze(tempDir.resolve("spring-project"));
        
        CrossTierVerificationReport report = new CrossTierVerifier.Builder()
            .backendModel(backendModel)
            .vaadinModel(vaadinModel)
            .build()
            .verify();
        
        assertNotNull(report);
        // Use the actual method name
        assertNotNull(report);
    }

    @Test
    void detectDeadCode() throws Exception {
        Path project = tempDir.resolve("spring-project");
        TargetProject targetProject = TargetProject.discover(project)
            .orElseThrow(() -> new IllegalStateException("No recognized build system"));
        
        DeadCodeDetector detector = new DeadCodeDetector.Builder().project(targetProject).build();
        DeadCodeReport report = detector.analyze();
        
        assertNotNull(report);
    }

    @Test
    void generateJsonReport() throws Exception {
        Path outputFile = tempDir.resolve("drift-report.json");
        
        DriftInspectorConfig config = new DriftInspectorConfig();
        DriftReport report = new DriftDetector(config).detect(
            tempDir.resolve("spring-project"), 
            tempDir.resolve("vaadin-project")
        );
        
        new JsonReportGenerator().generate(report, outputFile);
        assertTrue(Files.exists(outputFile));
        
        String content = Files.readString(outputFile);
        assertTrue(content.contains("orphanedVaadinBindings"));
    }
}