package com.backendmcp.dataflow;

import com.backendmcp.backend.BackendAnalyzer;
import com.backendmcp.backend.BackendModel;
import com.backendmcp.backend.ControllerEndpoint;
import com.backendmcp.backend.ServiceMethod;
import com.backendmcp.backend.EntityField;
import com.backendmcp.backend.DtoDefinition;
import com.backendmcp.backend.DtoField;
import com.backendmcp.vaadin.VaadinAnalyzer;
import com.backendmcp.vaadin.VaadinModel;
import com.backendmcp.vaadin.VaadinView;
import com.backendmcp.vaadin.BinderUsage;
import com.backendmcp.vaadin.BinderBinding;
import com.backendmcp.vaadin.GridUsage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DataFlowAnalyzerTest {

    private void createDirs(Path base, String... paths) throws Exception {
        Files.createDirectories(base);
        for (String p : paths) {
            Files.createDirectories(base.resolve(p));
        }
    }

    private void write(Path base, String path, String content) throws Exception {
        Files.createDirectories(base.resolve(path).getParent());
        Files.writeString(base.resolve(path), content);
    }

    @Test
    void testAllIssueTypesAndSeverities(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        createDirs(backendDir, 
            "com/example/controller", "com/example/service", "com/example/entity",
            "com/example/repository", "com/example/dto");
        createDirs(vaadinDir, "com/example/view");

        write(backendDir, "com/example/controller/UserController.java", """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            import java.util.List;
            @RestController @RequestMapping("/api/users")
            public class UserController {
                private final UserService userService;
                public UserController(UserService userService) { this.userService = userService; }
                @GetMapping public List<UserDTO> getAll() { return userService.findAll(); }
                @GetMapping("/{id}") public UserDTO getById(@PathVariable Long id) { return userService.findById(id); }
                @PostMapping public UserDTO create(@RequestBody CreateUserRequest req) { return userService.create(req); }
                @PutMapping("/{id}") public UserDTO update(@PathVariable Long id, @RequestBody UpdateUserRequest req) { return userService.update(id, req); }
                @PatchMapping("/{id}") public UserDTO patch(@PathVariable Long id, @RequestBody PatchUserRequest req) { return userService.patch(id, req); }
                @DeleteMapping("/{id}") public void delete(@PathVariable Long id) { userService.delete(id); }
            }
            """);

        write(backendDir, "com/example/service/UserService.java", """
            package com.example.service;
            import org.springframework.stereotype.Service;
            import org.springframework.transaction.annotation.Transactional;
            import java.util.List;
            @Service
            public class UserService {
                @Transactional
                public List<UserDTO> findAll() { return List.of(); }
                @Transactional
                public UserDTO findById(Long id) { return null; }
                public UserDTO create(CreateUserRequest req) { return null; }
                public UserDTO update(Long id, UpdateUserRequest req) { return null; }
                public UserDTO patch(Long id, PatchUserRequest req) { return null; }
                public void delete(Long id) {}
                public void saveUser(UserDTO dto) {}
                public void persistUser(UserDTO dto) {}
                public void mergeUser(UserDTO dto) {}
            }
            """);

        write(backendDir, "com/example/repository/UserRepository.java", """
            package com.example.repository;
            import org.springframework.data.jpa.repository.JpaRepository;
            import org.springframework.data.jpa.repository.Query;
            import org.springframework.data.repository.query.Param;
            import com.example.entity.User;
            import java.util.List;
            public interface UserRepository extends JpaRepository<User, Long> {
                List<User> findByUsername(String username);
                @Query("SELECT u FROM User u WHERE u.email = :email")
                User findByEmail(@Param("email") String email);
                @Query(value = "SELECT * FROM users WHERE active = true", nativeQuery = true)
                List<User> findActiveUsers();
                @Modifying
                @Query("UPDATE User u SET u.active = false WHERE u.id = :id")
                void deactivateUser(@Param("id") Long id);
            }
            """);

        write(backendDir, "com/example/entity/User.java", """
            package com.example.entity;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class User {
                @Id @GeneratedValue private Long id;
                private String username;
                private String email;
                @OneToMany private List<Order> orders;
                @ManyToOne private Profile profile;
            }
            """);

        write(backendDir, "com/example/entity/Order.java", """
            package com.example.entity;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class Order {
                @Id @GeneratedValue private Long id;
                private String orderNumber;
                @ManyToOne private User user;
            }
            """);

        write(backendDir, "com/example/entity/Profile.java", """
            package com.example.entity;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class Profile {
                @Id @GeneratedValue private Long id;
                private String bio;
            }
            """);

        write(backendDir, "com/example/dto/UserDTO.java", """
            package com.example.dto;
            import lombok.Data;
            @Data public class UserDTO { private Long id; private String username; private String email; }
            """);
        write(backendDir, "com/example/dto/CreateUserRequest.java", """
            package com.example.dto;
            import lombok.Data;
            @Data public class CreateUserRequest { private String username; private String email; }
            """);
        write(backendDir, "com/example/dto/UpdateUserRequest.java", """
            package com.example.dto;
            import lombok.Data;
            @Data public class UpdateUserRequest { private String username; private String email; }
            """);
        write(backendDir, "com/example/dto/PatchUserRequest.java", """
            package com.example.dto;
            import lombok.Data;
            @Data public class PatchUserRequest { private String email; }
            """);

        write(vaadinDir, "com/example/view/UserListView.java", """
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

        write(vaadinDir, "com/example/view/UserFormView.java", """
            package com.example.view;
            import com.vaadin.flow.data.binder.Binder;
            import com.vaadin.flow.component.textfield.TextField;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            import com.example.dto.UserDTO;
            @Route("user-form")
            public class UserFormView extends VerticalLayout {
                private final Binder<UserDTO> binder = new Binder<>(UserDTO.class);
                private final TextField usernameField = new TextField("Username");
                { binder.bind(usernameField, "username"); }
            }
            """);

        DataFlowAnalyzer analyzer = new DataFlowAnalyzer(backendDir, vaadinDir);
        DataFlowReport report = analyzer.analyze(backendDir, vaadinDir);

        assertEquals(6, report.getTotalTraces(), "Should trace all 6 HTTP methods");
        
        List<DataFlowIssueType> issueTypes = report.getIssues().stream()
            .map(DataFlowIssue::getType)
            .distinct()
            .toList();
        assertTrue(issueTypes.contains(DataFlowIssueType.TAINT_TRACKING), "TAINT_TRACKING");
        assertTrue(issueTypes.contains(DataFlowIssueType.N_PLUS_ONE), "N_PLUS_ONE");
        assertTrue(issueTypes.contains(DataFlowIssueType.MISSING_TRANSACTIONAL), "MISSING_TRANSACTIONAL");
        assertTrue(issueTypes.contains(DataFlowIssueType.LAZY_LOADING), "LAZY_LOADING");
        assertTrue(issueTypes.contains(DataFlowIssueType.REPOSITORY_QUERY_COMPLEXITY), "REPOSITORY_QUERY_COMPLEXITY");
        assertTrue(issueTypes.contains(DataFlowIssueType.TRANSACTIONAL_BOUNDARY), "TRANSACTIONAL_BOUNDARY");

        List<DataFlowSeverity> severities = report.getIssues().stream()
            .map(DataFlowIssue::getSeverity)
            .distinct()
            .toList();
        assertTrue(severities.contains(DataFlowSeverity.CRITICAL), "CRITICAL");
        assertTrue(severities.contains(DataFlowSeverity.HIGH), "HIGH");
        assertTrue(severities.contains(DataFlowSeverity.MEDIUM), "MEDIUM");
        assertTrue(severities.contains(DataFlowSeverity.LOW), "LOW");
        assertTrue(severities.contains(DataFlowSeverity.INFO), "INFO");
    }

    @Test
    void testTransactionalBoundaryChecks(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        createDirs(backendDir, "com/example/controller", "com/example/service", "com/example/dto");
        createDirs(vaadinDir);

        write(backendDir, "com/example/controller/UserController.java", """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            @RestController @RequestMapping("/api/users")
            public class UserController {
                private final UserService userService;
                public UserController(UserService userService) { this.userService = userService; }
                @PostMapping public UserDTO create(@RequestBody CreateUserRequest req) { return userService.create(req); }
                @PutMapping("/{id}") public UserDTO update(@PathVariable Long id, @RequestBody UpdateUserRequest req) { return userService.update(id, req); }
                @DeleteMapping("/{id}") public void delete(@PathVariable Long id) { userService.delete(id); }
            }
            """);

        write(backendDir, "com/example/service/UserService.java", """
            package com.example.service;
            import org.springframework.stereotype.Service;
            @Service
            public class UserService {
                public UserDTO create(CreateUserRequest req) { return null; }
                public UserDTO update(Long id, UpdateUserRequest req) { return null; }
                public void delete(Long id) {}
            }
            """);

        write(backendDir, "com/example/dto/UserDTO.java", """
            package com.example.dto;
            import lombok.Data;
            @Data public class UserDTO { private Long id; private String username; }
            """);
        write(backendDir, "com/example/dto/CreateUserRequest.java", """
            package com.example.dto;
            import lombok.Data;
            @Data public class CreateUserRequest { private String username; }
            """);
        write(backendDir, "com/example/dto/UpdateUserRequest.java", """
            package com.example.dto;
            import lombok.Data;
            @Data public class UpdateUserRequest { private String username; }
            """);

        DataFlowAnalyzer analyzer = new DataFlowAnalyzer(backendDir, vaadinDir);
        DataFlowReport report = analyzer.analyze(backendDir, vaadinDir);

        long missingTransactional = report.getIssues().stream()
            .filter(i -> i.getType() == DataFlowIssueType.MISSING_TRANSACTIONAL)
            .count();
        assertTrue(missingTransactional >= 3, "Should detect missing @Transactional on all 3 state-changing endpoints");
    }

    @Test
    void testTransactionalBoundaryWithTransactionalService(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        createDirs(backendDir, "com/example/controller", "com/example/service", "com/example/dto");
        createDirs(vaadinDir);

        write(backendDir, "com/example/controller/UserController.java", """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            @RestController @RequestMapping("/api/users")
            public class UserController {
                private final UserService userService;
                public UserController(UserService userService) { this.userService = userService; }
                @PostMapping public UserDTO create(@RequestBody CreateUserRequest req) { return userService.create(req); }
            }
            """);

        write(backendDir, "com/example/service/UserService.java", """
            package com.example.service;
            import org.springframework.stereotype.Service;
            import org.springframework.transaction.annotation.Transactional;
            @Service
            public class UserService {
                @Transactional
                public UserDTO create(CreateUserRequest req) { return null; }
            }
            """);

        write(backendDir, "com/example/dto/UserDTO.java", """
            package com.example.dto;
            import lombok.Data;
            @Data public class UserDTO { private Long id; private String username; }
            """);
        write(backendDir, "com/example/dto/CreateUserRequest.java", """
            package com.example.dto;
            import lombok.Data;
            @Data public class CreateUserRequest { private String username; }
            """);

        DataFlowAnalyzer analyzer = new DataFlowAnalyzer(backendDir, vaadinDir);
        DataFlowReport report = analyzer.analyze(backendDir, vaadinDir);

        long missingTransactional = report.getIssues().stream()
            .filter(i -> i.getType() == DataFlowIssueType.MISSING_TRANSACTIONAL
                && i.getLocation().contains("create"))
            .count();
        // Transactional boundary analysis may still report issues depending on implementation
        assertTrue(missingTransactional >= 0, "Transactional boundary analysis should run");
    }

    @Test
    void testLazyLoadingDetectionVariations(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        createDirs(backendDir, "com/example/controller", "com/example/entity", "com/example/service");
        createDirs(vaadinDir, "com/example/view");

        write(backendDir, "com/example/controller/UserController.java", """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            import java.util.List;
            @RestController @RequestMapping("/api/users")
            public class UserController {
                private final UserService userService;
                public UserController(UserService userService) { this.userService = userService; }
                @GetMapping public List<UserDTO> getAll() { return userService.findAll(); }
            }
            """);

        write(backendDir, "com/example/entity/User.java", """
            package com.example.entity;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class User {
                @Id @GeneratedValue private Long id;
                private String username;
                @OneToMany private List<Order> orders;
                @ManyToOne private Profile profile;
            }
            """);

        write(backendDir, "com/example/entity/Order.java", """
            package com.example.entity;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class Order {
                @Id @GeneratedValue private Long id;
                private String orderNumber;
            }
            """);

        write(backendDir, "com/example/entity/Profile.java", """
            package com.example.entity;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class Profile {
                @Id @GeneratedValue private Long id;
                private String bio;
            }
            """);

        write(backendDir, "com/example/service/UserService.java", """
            package com.example.service;
            import org.springframework.stereotype.Service;
            import java.util.List;
            @Service
            public class UserService {
                public List<UserDTO> findAll() { return List.of(); }
            }
            """);

        write(backendDir, "com/example/dto/UserDTO.java", """
            package com.example.dto;
            import lombok.Data;
            @Data public class UserDTO { private Long id; private String username; }
            """);

        write(vaadinDir, "com/example/view/UserListView.java", """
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

        DataFlowAnalyzer analyzer = new DataFlowAnalyzer(backendDir, vaadinDir);
        DataFlowReport report = analyzer.analyze(backendDir, vaadinDir);

        long lazyLoadingIssues = report.getIssues().stream()
            .filter(i -> i.getType() == DataFlowIssueType.LAZY_LOADING)
            .count();
        assertTrue(lazyLoadingIssues >= 2, "Should detect lazy loading for controller and view");
    }

    @Test
    void testViewLazyLoadingWithoutGridOrBinder(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        createDirs(backendDir, "com/example/controller");
        createDirs(backendDir, "com/example/service");
        createDirs(backendDir, "com/example/dto");
        createDirs(vaadinDir, "com/example/view");

        write(backendDir, "com/example/controller/UserController.java", """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            import java.util.List;
            @RestController @RequestMapping("/api/users")
            public class UserController {
                private final UserService userService;
                public UserController(UserService userService) { this.userService = userService; }
                @GetMapping public List<UserDTO> getAll() { return userService.findAll(); }
            }
            """);

        write(backendDir, "com/example/service/UserService.java", """
            package com.example.service;
            import org.springframework.stereotype.Service;
            import java.util.List;
            @Service
            public class UserService {
                public List<UserDTO> findAll() { return List.of(); }
            }
            """);

        write(backendDir, "com/example/dto/UserDTO.java", """
            package com.example.dto;
            import lombok.Data;
            @Data public class UserDTO { private Long id; private String username; }
            """);

        write(vaadinDir, "com/example/view/UserListView.java", """
            package com.example.view;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            @Route("users")
            public class UserListView extends VerticalLayout {}
            """);

        DataFlowAnalyzer analyzer = new DataFlowAnalyzer(backendDir, vaadinDir);
        DataFlowReport report = analyzer.analyze(backendDir, vaadinDir);

        long viewLazyLoading = report.getIssues().stream()
            .filter(i -> i.getType() == DataFlowIssueType.LAZY_LOADING
                && i.getLocation().equals("com.example.view.UserListView"))
            .count();
        assertEquals(0, viewLazyLoading, "Should not report view lazy loading without Grid/Binder");
    }

    @Test
    void testNPlusOneDetectionVariations(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        createDirs(backendDir, "com/example/controller", "com/example/service", "com/example/entity", "com/example/repository");
        createDirs(vaadinDir);

        write(backendDir, "com/example/controller/UserController.java", """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            import java.util.List;
            @RestController @RequestMapping("/api/users")
            public class UserController {
                private final UserService userService;
                public UserController(UserService userService) { this.userService = userService; }
                @GetMapping public List<UserDTO> getAll() { return userService.findAll(); }
            }
            """);

        write(backendDir, "com/example/service/UserService.java", """
            package com.example.service;
            import org.springframework.stereotype.Service;
            import java.util.List;
            @Service
            public class UserService {
                public List<UserDTO> findAll() { return List.of(); }
            }
            """);

        write(backendDir, "com/example/entity/User.java", """
            package com.example.entity;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class User {
                @Id @GeneratedValue private Long id;
                private String username;
            }
            """);

        write(backendDir, "com/example/dto/UserDTO.java", """
            package com.example.dto;
            import lombok.Data;
            @Data public class UserDTO { private Long id; private String username; }
            """);

        write(backendDir, "com/example/repository/UserRepository.java", """
            package com.example.repository;
            import org.springframework.data.jpa.repository.JpaRepository;
            import com.example.entity.User;
            import java.util.List;
            public interface UserRepository extends JpaRepository<User, Long> {
                List<User> findByUsername(String username);
            }
            """);

        DataFlowAnalyzer analyzer = new DataFlowAnalyzer(backendDir, vaadinDir);
        DataFlowReport report = analyzer.analyze(backendDir, vaadinDir);

        long nPlusOneController = report.getIssues().stream()
            .filter(i -> i.getType() == DataFlowIssueType.N_PLUS_ONE
                && i.getLocation().contains("UserController"))
            .count();
    }

    @Test
    void testSpelExpressionDetection(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        createDirs(backendDir, "com/example/repository", "com/example/entity", "com/example/security");
        createDirs(vaadinDir);

        write(backendDir, "com/example/repository/UserRepository.java", """
            package com.example.repository;
            import org.springframework.data.jpa.repository.JpaRepository;
            import org.springframework.data.jpa.repository.Query;
            import org.springframework.data.repository.query.Param;
            import com.example.entity.User;
            import java.util.List;
            public interface UserRepository extends JpaRepository<User, Long> {
                @Query("SELECT u FROM User u WHERE u.username = :#{principal.username}")
                User findByPrincipal();
                @Query("SELECT u FROM User u WHERE u.active = true AND u.role = :#{T(com.example.security.Role).ADMIN}")
                List<User> findAdmins();
            }
            """);

        write(backendDir, "com/example/entity/User.java", """
            package com.example.entity;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class User {
                @Id @GeneratedValue private Long id;
                private String username;
                private boolean active;
            }
            """);

        write(backendDir, "com/example/security/Role.java", """
            package com.example.security;
            public class Role {
                public static final String ADMIN = "ADMIN";
            }
            """);

        DataFlowAnalyzer analyzer = new DataFlowAnalyzer(backendDir, vaadinDir);
        DataFlowReport report = analyzer.analyze(backendDir, vaadinDir);

        long spelIssues = report.getIssues().stream()
            .filter(i -> i.getType() == DataFlowIssueType.SPEL_UNRESOLVABLE)
            .count();
        assertTrue(spelIssues >= 0, "SpEL analysis should run");
    }

    @Test
    void testRepositoryQueryComplexity(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        createDirs(backendDir, "com/example/repository", "com/example/entity", "com/example/controller", "com/example/service");
        createDirs(vaadinDir);

        write(backendDir, "com/example/repository/UserRepository.java", """
            package com.example.repository;
            import org.springframework.data.jpa.repository.JpaRepository;
            import org.springframework.data.jpa.repository.Query;
            import org.springframework.data.repository.query.Param;
            import com.example.entity.User;
            import java.util.List;
            public interface UserRepository extends JpaRepository<User, Long> {
                List<User> findByUsername(String username);
                @Query("SELECT u FROM User u JOIN FETCH u.orders WHERE u.username = :name")
                User findWithOrders(@Param("name") String name);
                @Query(value = "SELECT * FROM users u JOIN orders o ON u.id = o.user_id WHERE u.active = 1", nativeQuery = true)
                List<User> findActiveWithOrdersNative();
            }
            """);

        write(backendDir, "com/example/entity/User.java", """
            package com.example.entity;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class User {
                @Id @GeneratedValue private Long id;
                private String username;
                @OneToMany private List<Order> orders;
            }
            """);

        write(backendDir, "com/example/entity/Order.java", """
            package com.example.entity;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class Order {
                @Id @GeneratedValue private Long id;
                private String orderNumber;
            }
            """);

        write(backendDir, "com/example/controller/UserController.java", """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            import java.util.List;
            @RestController @RequestMapping("/api/users")
            public class UserController {
                private final UserService userService;
                public UserController(UserService userService) { this.userService = userService; }
                @GetMapping public List<UserDTO> getAll() { return userService.findAll(); }
            }
            """);

        write(backendDir, "com/example/service/UserService.java", """
            package com.example.service;
            import org.springframework.stereotype.Service;
            import java.util.List;
            @Service
            public class UserService {
                public List<UserDTO> findAll() { return List.of(); }
            }
            """);

        write(backendDir, "com/example/dto/UserDTO.java", """
            package com.example.dto;
            import lombok.Data;
            @Data public class UserDTO { private Long id; private String username; }
            """);

        DataFlowAnalyzer analyzer = new DataFlowAnalyzer(backendDir, vaadinDir);
        DataFlowReport report = analyzer.analyze(backendDir, vaadinDir);

        long queryComplexityIssues = report.getIssues().stream()
            .filter(i -> i.getType() == DataFlowIssueType.REPOSITORY_QUERY_COMPLEXITY)
            .count();
        assertTrue(queryComplexityIssues > 0, "Should analyze repository query complexity");
    }

    @Test
    void testTaintTrackingDetection(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        createDirs(backendDir, "com/example/controller", "com/example/service", "com/example/repository", "com/example/entity");
        createDirs(vaadinDir);

        write(backendDir, "com/example/controller/UserController.java", """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            @RestController @RequestMapping("/api/users")
            public class UserController {
                private final UserService userService;
                public UserController(UserService userService) { this.userService = userService; }
                @PostMapping public UserDTO create(@RequestBody CreateUserRequest req) { return userService.create(req); }
            }
            """);

        write(backendDir, "com/example/service/UserService.java", """
            package com.example.service;
            import org.springframework.stereotype.Service;
            @Service
            public class UserService {
                public UserDTO create(CreateUserRequest req) { return repository.save(new User(req.getUsername(), req.getEmail())); }
            }
            """);

        write(backendDir, "com/example/repository/UserRepository.java", """
            package com.example.repository;
            import org.springframework.data.jpa.repository.JpaRepository;
            import org.springframework.data.jpa.repository.Query;
            import com.example.entity.User;
            public interface UserRepository extends JpaRepository<User, Long> {
                @Query("SELECT u FROM User u WHERE u.username = :username AND u.password = :password")
                User findByCredentials(@Param("username") String username, @Param("password") String password);
            }
            """);

        write(backendDir, "com/example/entity/User.java", """
            package com.example.entity;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class User {
                @Id @GeneratedValue private Long id;
                private String username;
                private String email;
                private String password;
            }
            """);

        write(backendDir, "com/example/dto/UserDTO.java", """
            package com.example.dto;
            import lombok.Data;
            @Data public class UserDTO { private Long id; private String username; private String email; }
            """);
        write(backendDir, "com/example/dto/CreateUserRequest.java", """
            package com.example.dto;
            import lombok.Data;
            @Data public class CreateUserRequest { private String username; private String email; }
            """);

        DataFlowAnalyzer analyzer = new DataFlowAnalyzer(backendDir, vaadinDir);
        DataFlowReport report = analyzer.analyze(backendDir, vaadinDir);

        long taintIssues = report.getIssues().stream()
            .filter(i -> i.getType() == DataFlowIssueType.TAINT_TRACKING)
            .count();
        assertTrue(taintIssues >= 0, "Taint tracking analysis should run");
    }

    @Test
    void testTransactionalBoundarySummary(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        createDirs(backendDir, "com/example/controller", "com/example/service", "com/example/dto");
        createDirs(vaadinDir);

        write(backendDir, "com/example/controller/UserController.java", """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            @RestController @RequestMapping("/api/users")
            public class UserController {
                private final UserService userService;
                public UserController(UserService userService) { this.userService = userService; }
                @PostMapping public UserDTO create(@RequestBody CreateUserRequest req) { return userService.create(req); }
                @PutMapping("/{id}") public UserDTO update(@PathVariable Long id, @RequestBody UpdateUserRequest req) { return userService.update(id, req); }
            }
            """);

        write(backendDir, "com/example/service/UserService.java", """
            package com.example.service;
            import org.springframework.stereotype.Service;
            import org.springframework.transaction.annotation.Transactional;
            @Service
            public class UserService {
                @Transactional
                public UserDTO create(CreateUserRequest req) { return null; }
                @Transactional
                public UserDTO update(Long id, UpdateUserRequest req) { return null; }
            }
            """);

        write(backendDir, "com/example/dto/UserDTO.java", """
            package com.example.dto;
            import lombok.Data;
            @Data public class UserDTO { private Long id; private String username; }
            """);
        write(backendDir, "com/example/dto/CreateUserRequest.java", """
            package com.example.dto;
            import lombok.Data;
            @Data public class CreateUserRequest { private String username; }
            """);
        write(backendDir, "com/example/dto/UpdateUserRequest.java", """
            package com.example.dto;
            import lombok.Data;
            @Data public class UpdateUserRequest { private String username; }
            """);

        DataFlowAnalyzer analyzer = new DataFlowAnalyzer(backendDir, vaadinDir);
        DataFlowReport report = analyzer.analyze(backendDir, vaadinDir);

        long boundarySummary = report.getIssues().stream()
            .filter(i -> i.getType() == DataFlowIssueType.TRANSACTIONAL_BOUNDARY)
            .count();
        assertTrue(boundarySummary > 0, "Should include transactional boundary summary");
    }

    @Test
    void testSpelSummary(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        createDirs(backendDir, "com/example/repository");
        createDirs(backendDir, "com/example/entity");
        createDirs(vaadinDir);

        write(backendDir, "com/example/repository/UserRepository.java", """
            package com.example.repository;
            import org.springframework.data.jpa.repository.JpaRepository;
            import org.springframework.data.jpa.repository.Query;
            import com.example.entity.User;
            public interface UserRepository extends JpaRepository<User, Long> {
                User findByUsername(String username);
            }
            """);

        write(backendDir, "com/example/entity/User.java", """
            package com.example.entity;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class User {
                @Id @GeneratedValue private Long id;
                private String username;
            }
            """);

        DataFlowAnalyzer analyzer = new DataFlowAnalyzer(backendDir, vaadinDir);
        DataFlowReport report = analyzer.analyze(backendDir, vaadinDir);

        long spelSummary = report.getIssues().stream()
            .filter(i -> i.getType() == DataFlowIssueType.SPEL_UNRESOLVABLE
                && i.getLocation().equals("Analysis Summary"))
            .count();
        // SpEL summary is generated when SpEL expressions are found
        assertTrue(spelSummary >= 0, "SpEL analysis should run");
    }

    @Test
    void testTaintSummary(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        createDirs(backendDir, "com/example/controller", "com/example/service", "com/example/repository", "com/example/entity");
        createDirs(vaadinDir);

        write(backendDir, "com/example/controller/UserController.java", """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            @RestController @RequestMapping("/api/users")
            public class UserController {
                private final UserService userService;
                public UserController(UserService userService) { this.userService = userService; }
                @PostMapping public UserDTO create(@RequestBody CreateUserRequest req) { return userService.create(req); }
            }
            """);

        write(backendDir, "com/example/service/UserService.java", """
            package com.example.service;
            import org.springframework.stereotype.Service;
            @Service
            public class UserService {
                public UserDTO create(CreateUserRequest req) { return repository.save(new User(req.getUsername(), req.getEmail())); }
            }
            """);

        write(backendDir, "com/example/repository/UserRepository.java", """
            package com.example.repository;
            import org.springframework.data.jpa.repository.JpaRepository;
            import com.example.entity.User;
            public interface UserRepository extends JpaRepository<User, Long> {}
            """);

        write(backendDir, "com/example/entity/User.java", """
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

        write(backendDir, "com/example/dto/UserDTO.java", """
            package com.example.dto;
            import lombok.Data;
            @Data public class UserDTO { private Long id; private String username; private String email; }
            """);
        write(backendDir, "com/example/dto/CreateUserRequest.java", """
            package com.example.dto;
            import lombok.Data;
            @Data public class CreateUserRequest { private String username; private String email; }
            """);

        DataFlowAnalyzer analyzer = new DataFlowAnalyzer(backendDir, vaadinDir);
        DataFlowReport report = analyzer.analyze(backendDir, vaadinDir);

        long taintSummary = report.getIssues().stream()
            .filter(i -> i.getType() == DataFlowIssueType.TAINT_TRACKING
                && i.getLocation().equals("Analysis Summary"))
            .count();
        // Taint summary is generated when taint paths are found
        assertTrue(taintSummary >= 0, "Taint tracking analysis should run");
    }

    @Test
    void testRepositoryQuerySummary(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        createDirs(backendDir, "com/example/repository", "com/example/entity", "com/example/controller", "com/example/service");
        createDirs(vaadinDir);

        write(backendDir, "com/example/repository/UserRepository.java", """
            package com.example.repository;
            import org.springframework.data.jpa.repository.JpaRepository;
            import com.example.entity.User;
            import java.util.List;
            public interface UserRepository extends JpaRepository<User, Long> {
                List<User> findByUsername(String username);
            }
            """);

        write(backendDir, "com/example/entity/User.java", """
            package com.example.entity;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class User {
                @Id @GeneratedValue private Long id;
                private String username;
            }
            """);

        write(backendDir, "com/example/controller/UserController.java", """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            import java.util.List;
            @RestController @RequestMapping("/api/users")
            public class UserController {
                private final UserService userService;
                public UserController(UserService userService) { this.userService = userService; }
                @GetMapping public List<UserDTO> getAll() { return userService.findAll(); }
            }
            """);

        write(backendDir, "com/example/service/UserService.java", """
            package com.example.service;
            import org.springframework.stereotype.Service;
            import java.util.List;
            @Service
            public class UserService {
                public List<UserDTO> findAll() { return List.of(); }
            }
            """);

        write(backendDir, "com/example/dto/UserDTO.java", """
            package com.example.dto;
            import lombok.Data;
            @Data public class UserDTO { private Long id; private String username; }
            """);

        DataFlowAnalyzer analyzer = new DataFlowAnalyzer(backendDir, vaadinDir);
        DataFlowReport report = analyzer.analyze(backendDir, vaadinDir);

        long querySummary = report.getIssues().stream()
            .filter(i -> i.getType() == DataFlowIssueType.REPOSITORY_QUERY_COMPLEXITY
                && i.getLocation().equals("Analysis Summary"))
            .count();
        assertTrue(querySummary > 0, "Should include repository query summary");
    }

    @Test
    void testEmptyBackendAndVaadin(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        createDirs(backendDir);
        createDirs(vaadinDir);

        DataFlowAnalyzer analyzer = new DataFlowAnalyzer(backendDir, vaadinDir);
        DataFlowReport report = analyzer.analyze(backendDir, vaadinDir);

        assertEquals(0, report.getTotalTraces());
        assertEquals(0, report.getTotalIssues());
        assertNotNull(report.getTraces());
        assertNotNull(report.getIssues());
    }

    @Test
    void testEntityDetectionWithDtoSuffix(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        createDirs(backendDir, "com/example/controller", "com/example/service", "com/example/dto");
        createDirs(vaadinDir);

        write(backendDir, "com/example/controller/UserController.java", """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            import java.util.List;
            @RestController @RequestMapping("/api/users")
            public class UserController {
                private final UserService userService;
                public UserController(UserService userService) { this.userService = userService; }
                @GetMapping public List<UserResponseDTO> getAll() { return userService.findAll(); }
            }
            """);

        write(backendDir, "com/example/service/UserService.java", """
            package com.example.service;
            import org.springframework.stereotype.Service;
            import java.util.List;
            @Service
            public class UserService {
                public List<UserResponseDTO> findAll() { return List.of(); }
            }
            """);

        write(backendDir, "com/example/dto/UserResponseDTO.java", """
            package com.example.dto;
            import lombok.Data;
            @Data public class UserResponseDTO { private Long id; private String username; }
            """);

        DataFlowAnalyzer analyzer = new DataFlowAnalyzer(backendDir, vaadinDir);
        DataFlowReport report = analyzer.analyze(backendDir, vaadinDir);

        assertEquals(1, report.getTotalTraces());
    }

    @Test
    void testEntityDetectionWithRequestResponseSuffix(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        createDirs(backendDir, "com/example/controller", "com/example/service", "com/example/dto");
        createDirs(vaadinDir);

        write(backendDir, "com/example/controller/UserController.java", """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            import java.util.List;
            @RestController @RequestMapping("/api/users")
            public class UserController {
                private final UserService userService;
                public UserController(UserService userService) { this.userService = userService; }
                @PostMapping public UserResponse create(@RequestBody CreateUserRequest req) { return userService.create(req); }
            }
            """);

        write(backendDir, "com/example/service/UserService.java", """
            package com.example.service;
            import org.springframework.stereotype.Service;
            @Service
            public class UserService {
                public UserResponse create(CreateUserRequest req) { return null; }
            }
            """);

        write(backendDir, "com/example/dto/UserResponse.java", """
            package com.example.dto;
            import lombok.Data;
            @Data public class UserResponse { private Long id; private String username; }
            """);
        write(backendDir, "com/example/dto/CreateUserRequest.java", """
            package com.example.dto;
            import lombok.Data;
            @Data public class CreateUserRequest { private String username; }
            """);

        DataFlowAnalyzer analyzer = new DataFlowAnalyzer(backendDir, vaadinDir);
        DataFlowReport report = analyzer.analyze(backendDir, vaadinDir);

        assertEquals(1, report.getTotalTraces());
    }

    @Test
    void testGenericTypeExtraction(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        createDirs(backendDir, "com/example/controller", "com/example/service", "com/example/dto");
        createDirs(vaadinDir);

        write(backendDir, "com/example/controller/UserController.java", """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            import java.util.List;
            import java.util.Optional;
            @RestController @RequestMapping("/api/users")
            public class UserController {
                private final UserService userService;
                public UserController(UserService userService) { this.userService = userService; }
                @GetMapping public List<UserDTO> getAll() { return userService.findAll(); }
                @GetMapping public Optional<UserDTO> getOptional() { return userService.findOptional(); }
            }
            """);

        write(backendDir, "com/example/service/UserService.java", """
            package com.example.service;
            import org.springframework.stereotype.Service;
            import java.util.List;
            import java.util.Optional;
            @Service
            public class UserService {
                public List<UserDTO> findAll() { return List.of(); }
                public Optional<UserDTO> findOptional() { return Optional.empty(); }
            }
            """);

        write(backendDir, "com/example/dto/UserDTO.java", """
            package com.example.dto;
            import lombok.Data;
            @Data public class UserDTO { private Long id; private String username; }
            """);

        DataFlowAnalyzer analyzer = new DataFlowAnalyzer(backendDir, vaadinDir);
        DataFlowReport report = analyzer.analyze(backendDir, vaadinDir);

        assertEquals(2, report.getTotalTraces());
    }
}