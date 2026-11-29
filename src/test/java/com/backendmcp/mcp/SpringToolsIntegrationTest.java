package com.backendmcp.mcp;

import com.backendmcp.spring.SpringBeanAnalyzer;
import com.backendmcp.spring.SpringConfigValidator;
import com.backendmcp.vaadin.VaadinAnalyzer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class SpringToolsIntegrationTest {

    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() throws Exception {
        createSpringProject();
        createVaadinProject();
    }

    private void createSpringProject() throws Exception {
        Path srcMain = tempDir.resolve("spring-project/src/main/java/com/example");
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
            import java.util.List;
            public interface UserRepository extends JpaRepository<User, Long> {
                List<User> findByEmail(String email);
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
                public void sendWelcomeEmail(String email) {}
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

        // application.yml
        Path resources = tempDir.resolve("spring-project/src/main/resources");
        Files.createDirectories(resources);
        Files.writeString(resources.resolve("application.yml"), """
            server:
              port: 8080
            spring:
              application:
                name: test-app
              datasource:
                url: jdbc:h2:mem:testdb
            """);
    }

    private void createVaadinProject() throws Exception {
        Path srcMain = tempDir.resolve("vaadin-project/src/main/java/com/example/view");
        Files.createDirectories(srcMain);

        // MainLayout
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
                        new RouterLink("Users", UserView.class),
                        new RouterLink("Dashboard", DashboardView.class)
                    );
                    addToDrawer(drawer);
                }
            }
            """);

        // UserView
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

        // DashboardView
        Files.writeString(srcMain.resolve("DashboardView.java"), """
            package com.example.view;
            import com.vaadin.flow.component.html.H2;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.vaadin.flow.router.PageTitle;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.server.auth.AnonymousAllowed;
            import jakarta.annotation.security.PermitAll;
            @Route(value = "dashboard", layout = MainLayout.class)
            @PageTitle("Dashboard")
            @PermitAll
            public class DashboardView extends VerticalLayout {
                public DashboardView() { add(new H2("Dashboard")); }
            }
            """);

        // UserService for Vaadin
        Path vaadinServiceDir = tempDir.resolve("vaadin-project/src/main/java/com/example/service");
        Files.createDirectories(vaadinServiceDir);
        Files.writeString(vaadinServiceDir.resolve("UserService.java"), """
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

        // User for Vaadin
        Files.writeString(vaadinServiceDir.resolve("User.java"), """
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
    void springFindBeansToolWorks() throws Exception {
        SpringBeanAnalyzer analyzer = new SpringBeanAnalyzer(tempDir.resolve("spring-project"));
        SpringBeanAnalyzer.SpringBeanAnalysis analysis = analyzer.analyzeSpringBeans(
            tempDir.resolve("spring-project"), true, true);

        assertNotNull(analysis.beans());
        assertFalse(analysis.beans().isEmpty());
        
        // Verify bean types found
        boolean hasService = analysis.beans().stream().anyMatch(b -> b.type().equals("Service"));
        boolean hasRepository = analysis.beans().stream().anyMatch(b -> b.type().equals("Repository"));
        boolean hasConfig = analysis.beans().stream().anyMatch(b -> b.type().equals("Configuration Bean"));

        assertTrue(hasService, "beans=" + analysis.beans().stream().map(SpringBeanAnalyzer.SpringBean::type).toList());
        assertTrue(hasRepository, "beans=" + analysis.beans().stream().map(SpringBeanAnalyzer.SpringBean::type).toList());
        assertTrue(hasConfig, "beans=" + analysis.beans().stream().map(SpringBeanAnalyzer.SpringBean::type).toList());
    }

    @Test
    void springFindEndpointsToolWorks() throws Exception {
        SpringBeanAnalyzer analyzer = new SpringBeanAnalyzer(tempDir.resolve("spring-project"));
        SpringBeanAnalyzer.SpringBeanAnalysis analysis = analyzer.analyzeSpringBeans(
            tempDir.resolve("spring-project"), false, false);

        assertNotNull(analysis.endpoints());
        assertFalse(analysis.endpoints().isEmpty());

        boolean hasGet = analysis.endpoints().stream()
            .anyMatch(e -> e.httpMethod().equals("GET") && e.path().equals("/api/users"));
        boolean hasPost = analysis.endpoints().stream()
            .anyMatch(e -> e.httpMethod().equals("POST") && e.path().equals("/api/users"));

        assertTrue(hasGet);
        assertTrue(hasPost);
    }

    @Test
    void springValidateConfigToolWorks() throws Exception {
        SpringConfigValidator validator = new SpringConfigValidator();
        SpringConfigValidator.ConfigValidationResult result = validator.validate(
            tempDir.resolve("spring-project"), "");

        assertTrue(result.valid(), "Valid config should pass: " + result.errors());
        assertTrue(result.errors().isEmpty());
    }

    @Test
    void springAnalyzeVaadinRoutesToolWorks() throws Exception {
        VaadinAnalyzer vaadinAnalyzer = new VaadinAnalyzer();
        com.backendmcp.vaadin.VaadinModel vaadinModel = vaadinAnalyzer.analyze(
            tempDir.resolve("vaadin-project"));

        SpringBeanAnalyzer backendAnalyzer = new SpringBeanAnalyzer(tempDir.resolve("spring-project"));
        SpringBeanAnalyzer.SpringBeanAnalysis backendAnalysis = backendAnalyzer.analyzeSpringBeans(
            tempDir.resolve("spring-project"), false, false);

        // Cross-tier verification
        assertFalse(vaadinModel.views().isEmpty(), "Should find Vaadin views");
        assertFalse(backendAnalysis.endpoints().isEmpty(), "Should find backend endpoints");

        // Verify view routes
        boolean hasUserView = vaadinModel.views().stream()
            .anyMatch(v -> v.routePath().equals("/users"));
        boolean hasDashboardView = vaadinModel.views().stream()
            .anyMatch(v -> v.routePath().equals("/dashboard"));

        assertTrue(hasUserView, "Should find /users view");
        assertTrue(hasDashboardView, "Should find /dashboard view");
    }
}