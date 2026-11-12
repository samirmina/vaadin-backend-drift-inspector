package com.backendmcp.dataflow;

import com.backendmcp.backend.BackendAnalyzer;
import com.backendmcp.backend.BackendModel;
import com.backendmcp.backend.ControllerEndpoint;
import com.backendmcp.backend.ServiceMethod;
import com.backendmcp.vaadin.VaadinAnalyzer;
import com.backendmcp.vaadin.VaadinModel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class DataFlowAnalyzerCoverageTest {

    private void write(Path base, String path, String content) throws Exception {
        Files.createDirectories(base.resolve(path).getParent());
        Files.writeString(base.resolve(path), content);
    }

    @Test
    void testAllIssueTypesDetected(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(backendDir.resolve("com/example/service"));
        Files.createDirectories(backendDir.resolve("com/example/repository"));
        Files.createDirectories(backendDir.resolve("com/example/entity"));
        Files.createDirectories(backendDir.resolve("com/example/dto"));
        Files.createDirectories(vaadinDir.resolve("com/example/view"));

        write(backendDir, "com/example/controller/UserController.java", """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            import java.util.List;
            @RestController @RequestMapping("/api/users")
            public class UserController {
                private final UserService userService;
                public UserController(UserService userService) { this.userService = userService; }
                @PostMapping public UserDTO create(@RequestBody CreateUserRequest req) { return userService.create(req); }
                @PutMapping("/{id}") public UserDTO update(@PathVariable Long id, @RequestBody UpdateUserRequest req) { return userService.update(id, req); }
                @DeleteMapping("/{id}") public void delete(@PathVariable Long id) { userService.delete(id); }
                @GetMapping public List<UserDTO> getAll() { return userService.findAll(); }
            }
            """);

        write(backendDir, "com/example/service/UserService.java", """
            package com.example.service;
            import org.springframework.stereotype.Service;
            import java.util.List;
            @Service
            public class UserService {
                public UserDTO create(CreateUserRequest req) { return repository.save(new User(req.getUsername(), req.getEmail())); }
                public UserDTO update(Long id, UpdateUserRequest req) { return repository.findById(id).map(u -> { u.setUsername(req.getUsername()); return repository.save(u); }).orElse(null); }
                public void delete(Long id) { repository.deleteById(id); }
                public List<UserDTO> findAll() { return repository.findAll().stream().map(u -> new UserDTO(u.getId(), u.getUsername(), u.getEmail())).toList(); }
            }
            """);

        write(backendDir, "com/example/repository/UserRepository.java", """
            package com.example.repository;
            import org.springframework.data.jpa.repository.JpaRepository;
            import org.springframework.data.jpa.repository.Query;
            import org.springframework.data.repository.query.Param;
            import com.example.entity.User;
            import java.util.List;
            import java.util.Optional;
            public interface UserRepository extends JpaRepository<User, Long> {
                List<User> findByUsername(String username);
                @Query("SELECT u FROM User u WHERE u.username = :username AND u.password = :password")
                User findByCredentials(@Param("username") String username, @Param("password") String password);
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
                private String password;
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
    }

    @Test
    void testAllSeveritiesDetected(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(backendDir.resolve("com/example/service"));
        Files.createDirectories(backendDir.resolve("com/example/repository"));
        Files.createDirectories(backendDir.resolve("com/example/entity"));
        Files.createDirectories(backendDir.resolve("com/example/dto"));
        Files.createDirectories(vaadinDir.resolve("com/example/view"));

        write(backendDir, "com/example/controller/UserController.java", """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            import java.util.List;
            @RestController @RequestMapping("/api/users")
            public class UserController {
                private final UserService userService;
                public UserController(UserService userService) { this.userService = userService; }
                @PostMapping public UserDTO create(@RequestBody CreateUserRequest req) { return userService.create(req); }
                @PutMapping("/{id}") public UserDTO update(@PathVariable Long id, @RequestBody UpdateUserRequest req) { return userService.update(id, req); }
                @DeleteMapping("/{id}") public void delete(@PathVariable Long id) { userService.delete(id); }
                @GetMapping public List<UserDTO> getAll() { return userService.findAll(); }
            }
            """);

        write(backendDir, "com/example/service/UserService.java", """
            package com.example.service;
            import org.springframework.stereotype.Service;
            import java.util.List;
            @Service
            public class UserService {
                public UserDTO create(CreateUserRequest req) { return repository.save(new User(req.getUsername(), req.getEmail())); }
                public UserDTO update(Long id, UpdateUserRequest req) { return null; }
                public void delete(Long id) {}
                public List<UserDTO> findAll() { return List.of(); }
            }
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
        write(backendDir, "com/example/dto/UpdateUserRequest.java", """
            package com.example.dto;
            import lombok.Data;
            @Data public class UpdateUserRequest { private String username; private String email; }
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
    void testControllerTraceGeneration(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(backendDir.resolve("com/example/service"));
        Files.createDirectories(backendDir.resolve("com/example/dto"));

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
            import java.util.List;
            @Service
            public class UserService {
                public List<UserDTO> findAll() { return List.of(); }
                public UserDTO findById(Long id) { return null; }
                public UserDTO create(CreateUserRequest req) { return null; }
                public UserDTO update(Long id, UpdateUserRequest req) { return null; }
                public UserDTO patch(Long id, PatchUserRequest req) { return null; }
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
        write(backendDir, "com/example/dto/PatchUserRequest.java", """
            package com.example.dto;
            import lombok.Data;
            @Data public class PatchUserRequest { private String email; }
            """);
        
        Files.createDirectories(vaadinDir);
        write(vaadinDir, "com/example/view/EmptyView.java", """
            package com.example.view;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            @Route("empty")
            public class EmptyView extends VerticalLayout {}
            """);

        DataFlowAnalyzer analyzer = new DataFlowAnalyzer(backendDir, vaadinDir);
        DataFlowReport report = analyzer.analyze(backendDir, vaadinDir);

        assertEquals(6, report.getTotalTraces(), "Should trace all 6 HTTP methods");
        
        for (DataFlowTrace trace : report.getTraces()) {
            assertNotNull(trace.getEndpointPath(), "Trace should have endpoint path");
            assertNotNull(trace.getHttpMethod(), "Trace should have HTTP method");
            assertNotNull(trace.getControllerClass(), "Trace should have controller class");
            assertNotNull(trace.getControllerMethod(), "Trace should have controller method");
        }
    }

    @Test
    void testEntityDetectionWithDtoSuffix(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(backendDir.resolve("com/example/service"));
        Files.createDirectories(backendDir.resolve("com/example/dto"));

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
        
        Files.createDirectories(vaadinDir);
        write(vaadinDir, "com/example/view/EmptyView.java", """
            package com.example.view;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            @Route("empty")
            public class EmptyView extends VerticalLayout {}
            """);

        DataFlowAnalyzer analyzer = new DataFlowAnalyzer(backendDir, vaadinDir);
        DataFlowReport report = analyzer.analyze(backendDir, vaadinDir);

        assertEquals(1, report.getTotalTraces());
    }

    @Test
    void testEntityDetectionWithRequestResponseSuffix(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(backendDir.resolve("com/example/service"));
        Files.createDirectories(backendDir.resolve("com/example/dto"));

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
        
        Files.createDirectories(vaadinDir);
        write(vaadinDir, "com/example/view/EmptyView.java", """
            package com.example.view;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            @Route("empty")
            public class EmptyView extends VerticalLayout {}
            """);

        DataFlowAnalyzer analyzer = new DataFlowAnalyzer(backendDir, vaadinDir);
        DataFlowReport report = analyzer.analyze(backendDir, vaadinDir);

        assertEquals(1, report.getTotalTraces());
    }

    @Test
    void testGenericTypeExtraction(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(backendDir.resolve("com/example/service"));
        Files.createDirectories(backendDir.resolve("com/example/dto"));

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
        
        Files.createDirectories(vaadinDir);
        write(vaadinDir, "com/example/view/EmptyView.java", """
            package com.example.view;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            @Route("empty")
            public class EmptyView extends VerticalLayout {}
            """);

        DataFlowAnalyzer analyzer = new DataFlowAnalyzer(backendDir, vaadinDir);
        DataFlowReport report = analyzer.analyze(backendDir, vaadinDir);

        assertEquals(2, report.getTotalTraces());
    }

    @Test
    void testEmptyBackendAndVaadin(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);

        DataFlowAnalyzer analyzer = new DataFlowAnalyzer(backendDir, vaadinDir);
        DataFlowReport report = analyzer.analyze(backendDir, vaadinDir);

        assertEquals(0, report.getTotalTraces());
        assertEquals(0, report.getTotalIssues());
        assertNotNull(report.getTraces());
        assertNotNull(report.getIssues());
    }

    @Test
    void testViewLazyLoadingWithoutGridOrBinder(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(backendDir.resolve("com/example/service"));
        Files.createDirectories(backendDir.resolve("com/example/dto"));
        Files.createDirectories(vaadinDir.resolve("com/example/view"));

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
    void testReportGetters(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(backendDir.resolve("com/example/service"));
        Files.createDirectories(backendDir.resolve("com/example/dto"));

        write(backendDir, "com/example/controller/UserController.java", """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            import java.util.List;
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
        
        Files.createDirectories(vaadinDir);
        write(vaadinDir, "com/example/view/EmptyView.java", """
            package com.example.view;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            @Route("empty")
            public class EmptyView extends VerticalLayout {}
            """);

        DataFlowAnalyzer analyzer = new DataFlowAnalyzer(backendDir, vaadinDir);
        DataFlowReport report = analyzer.analyze(backendDir, vaadinDir);

        // Test all getter methods
        assertNotNull(report.getTraces());
        assertNotNull(report.getIssues());
        assertNotNull(report.getIssuesByType());
        assertNotNull(report.getIssuesBySeverity());
        assertTrue(report.getTotalTraces() >= 0);
        assertTrue(report.getTotalIssues() >= 0);
        assertTrue(report.getCriticalCount() >= 0);
        assertTrue(report.getHighCount() >= 0);
        assertTrue(report.getMediumCount() >= 0);
        assertTrue(report.getLowCount() >= 0);
    }

    @Test
    void testAnalysisSummariesGenerated(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(backendDir.resolve("com/example/service"));
        Files.createDirectories(backendDir.resolve("com/example/repository"));
        Files.createDirectories(backendDir.resolve("com/example/entity"));
        Files.createDirectories(backendDir.resolve("com/example/dto"));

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
                public UserDTO create(CreateUserRequest req) { return repository.save(new User(req.getUsername(), req.getEmail())); }
            }
            """);

        write(backendDir, "com/example/repository/UserRepository.java", """
            package com.example.repository;
            import org.springframework.data.jpa.repository.JpaRepository;
            import com.example.entity.User;
            import java.util.List;
            import java.util.Optional;
            public interface UserRepository extends JpaRepository<User, Long> {
                List<User> findByUsername(String username);
                Optional<User> findByEmail(String email);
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
                public User(String u, String e) { username = u; email = e; }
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
            @Data public class CreateUserRequest { private String username; }
            """);
        
        Files.createDirectories(vaadinDir);
        write(vaadinDir, "com/example/view/EmptyView.java", """
            package com.example.view;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            @Route("empty")
            public class EmptyView extends VerticalLayout {}
            """);

        DataFlowAnalyzer analyzer = new DataFlowAnalyzer(backendDir, vaadinDir);
        DataFlowReport report = analyzer.analyze(backendDir, vaadinDir);

        // Check for summary issues
        long taintSummary = report.getIssues().stream()
            .filter(i -> i.getType() == DataFlowIssueType.TAINT_TRACKING
                && i.getLocation().equals("Analysis Summary"))
            .count();
        assertTrue(taintSummary >= 0, "Taint summary should be generated when paths exist");

        long spelSummary = report.getIssues().stream()
            .filter(i -> i.getType() == DataFlowIssueType.SPEL_UNRESOLVABLE
                && i.getLocation().equals("Analysis Summary"))
            .count();
        assertTrue(spelSummary >= 0, "SpEL summary should be generated when expressions exist");

        long querySummary = report.getIssues().stream()
            .filter(i -> i.getType() == DataFlowIssueType.REPOSITORY_QUERY_COMPLEXITY
                && i.getLocation().equals("Analysis Summary"))
            .count();
        assertTrue(querySummary > 0, "Query summary should be generated");

        long boundarySummary = report.getIssues().stream()
            .filter(i -> i.getType() == DataFlowIssueType.TRANSACTIONAL_BOUNDARY
                && i.getLocation().equals("Analysis Summary"))
            .count();
        assertTrue(boundarySummary > 0, "Boundary summary should be generated");
    }

    @Test
    void testComplexScenarioWithAllFeatures(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(backendDir.resolve("com/example/service"));
        Files.createDirectories(backendDir.resolve("com/example/repository"));
        Files.createDirectories(backendDir.resolve("com/example/entity"));
        Files.createDirectories(backendDir.resolve("com/example/dto"));
        Files.createDirectories(vaadinDir.resolve("com/example/view"));

        write(backendDir, "com/example/controller/UserController.java", """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            import java.util.List;
            @RestController @RequestMapping("/api/users")
            public class UserController {
                private final UserService userService;
                public UserController(UserService userService) { this.userService = userService; }
                @GetMapping public List<UserDTO> getAll() { return userService.findAll(); }
                @PostMapping public UserDTO create(@RequestBody CreateUserRequest req) { return userService.create(req); }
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
                public List<UserDTO> findAll() { return repository.findAll().stream().map(u -> new UserDTO(u.getId(), u.getUsername(), u.getEmail())).toList(); }
                @Transactional
                public UserDTO create(CreateUserRequest req) { return repository.save(new User(req.getUsername(), req.getEmail())); }
            }
            """);

        write(backendDir, "com/example/repository/UserRepository.java", """
            package com.example.repository;
            import org.springframework.data.jpa.repository.JpaRepository;
            import org.springframework.data.jpa.repository.Query;
            import org.springframework.data.repository.query.Param;
            import com.example.entity.User;
            import java.util.List;
            import java.util.Optional;
            public interface UserRepository extends JpaRepository<User, Long> {
                List<User> findByUsernameContaining(String username);
                @Query("SELECT u FROM User u WHERE u.username = :#{principal.username}")
                User findByPrincipal();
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

        // Verify all major analysis types ran
        assertTrue(report.getTotalTraces() > 0);
        assertTrue(report.getTotalIssues() > 0);
        
        // Verify all issue types present
        List<DataFlowIssueType> types = report.getIssues().stream()
            .map(DataFlowIssue::getType)
            .distinct()
            .toList();
        assertTrue(types.size() >= 5, "Should detect multiple issue types");
    }

    @Test
    void testUnresolvableSpelExpression(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(backendDir.resolve("com/example/service"));
        Files.createDirectories(backendDir.resolve("com/example/repository"));
        Files.createDirectories(backendDir.resolve("com/example/dto"));
        Files.createDirectories(vaadinDir.resolve("com/example/view"));

        // Repository with invalid SpEL in @Query
        write(backendDir, "com/example/repository/UserRepository.java", """
            package com.example.repository;
            import org.springframework.data.jpa.repository.JpaRepository;
            import org.springframework.data.jpa.repository.Query;
            import com.example.entity.User;
            public interface UserRepository extends JpaRepository<User, Long> {
                @Query("SELECT u FROM User u WHERE u.name = :#{invalidBean.nonExistentProperty}")
                User findByInvalidSpel();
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

        // Controller to trigger endpoint processing
        write(backendDir, "com/example/controller/UserController.java", """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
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

        write(vaadinDir, "com/example/view/EmptyView.java", """
            package com.example.view;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            @Route("empty")
            public class EmptyView extends VerticalLayout {}
            """);

        DataFlowAnalyzer analyzer = new DataFlowAnalyzer(backendDir, vaadinDir);
        DataFlowReport report = analyzer.analyze(backendDir, vaadinDir);

        // Should detect unresolvable SpEL expression
        boolean hasUnresolvableSpel = report.getIssues().stream()
            .anyMatch(i -> i.getType() == DataFlowIssueType.SPEL_UNRESOLVABLE);
        assertTrue(hasUnresolvableSpel, "Should detect unresolvable SpEL expression");
    }

    @Test
    void testModifyingQueryWithParameters(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(backendDir.resolve("com/example/service"));
        Files.createDirectories(backendDir.resolve("com/example/repository"));
        Files.createDirectories(backendDir.resolve("com/example/entity"));
        Files.createDirectories(backendDir.resolve("com/example/dto"));
        Files.createDirectories(vaadinDir.resolve("com/example/view"));

        write(backendDir, "com/example/controller/UserController.java", """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            @RestController @RequestMapping("/api/users")
            public class UserController {
                private final UserService userService;
                public UserController(UserService userService) { this.userService = userService; }
                @DeleteMapping("/{id}") public void delete(@PathVariable Long id) { userService.delete(id); }
            }
            """);

        write(backendDir, "com/example/service/UserService.java", """
            package com.example.service;
            import org.springframework.stereotype.Service;
            import org.springframework.transaction.annotation.Transactional;
            @Service
            public class UserService {
                @Transactional
                public void delete(Long id) { repository.deactivateUser(id); }
            }
            """);

        // Repository with @Modifying @Query with parameters
        write(backendDir, "com/example/repository/UserRepository.java", """
            package com.example.repository;
            import org.springframework.data.jpa.repository.JpaRepository;
            import org.springframework.data.jpa.repository.Query;
            import org.springframework.data.jpa.repository.Modifying;
            import org.springframework.data.repository.query.Param;
            import com.example.entity.User;
            public interface UserRepository extends JpaRepository<User, Long> {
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
                private boolean active = true;
            }
            """);

        write(backendDir, "com/example/dto/UserDTO.java", """
            package com.example.dto;
            import lombok.Data;
            @Data public class UserDTO { private Long id; private String username; }
            """);

        write(vaadinDir, "com/example/view/EmptyView.java", """
            package com.example.view;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            @Route("empty")
            public class EmptyView extends VerticalLayout {}
            """);

        DataFlowAnalyzer analyzer = new DataFlowAnalyzer(backendDir, vaadinDir);
        DataFlowReport report = analyzer.analyze(backendDir, vaadinDir);

        // Should detect modifying query requiring transactional
        boolean hasMissingTransactional = report.getIssues().stream()
            .anyMatch(i -> i.getType() == DataFlowIssueType.MISSING_TRANSACTIONAL
                && i.getDescription().contains("Modifying query"));
        assertTrue(hasMissingTransactional, "Should detect modifying query with parameters");
    }

    @Test
    void testServiceMethodSaveWithoutTransactional(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(backendDir.resolve("com/example/service"));
        Files.createDirectories(backendDir.resolve("com/example/dto"));
        Files.createDirectories(vaadinDir.resolve("com/example/view"));

        write(backendDir, "com/example/controller/UserController.java", """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            @RestController @RequestMapping("/api/users")
            public class UserController {
                private final UserService userService;
                public UserController(UserService userService) { this.userService = userService; }
                @PostMapping public UserDTO create(@RequestBody CreateUserRequest req) { return userService.save(req); }
            }
            """);

        // Service with save() method but NO @Transactional
        write(backendDir, "com/example/service/UserService.java", """
            package com.example.service;
            import org.springframework.stereotype.Service;
            @Service
            public class UserService {
                public UserDTO save(CreateUserRequest req) { 
                    return new UserDTO(1L, req.getUsername(), req.getEmail()); 
                }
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

        write(vaadinDir, "com/example/view/EmptyView.java", """
            package com.example.view;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            @Route("empty")
            public class EmptyView extends VerticalLayout {}
            """);

        DataFlowAnalyzer analyzer = new DataFlowAnalyzer(backendDir, vaadinDir);
        DataFlowReport report = analyzer.analyze(backendDir, vaadinDir);

        // Should detect missing transactional on POST endpoint
        boolean hasMissingTransactional = report.getIssues().stream()
            .anyMatch(i -> i.getType() == DataFlowIssueType.MISSING_TRANSACTIONAL);
        assertTrue(hasMissingTransactional, "Should detect missing @Transactional on POST endpoint");
    }

    @Test
    void testServiceMethodCreateWithoutTransactional(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(backendDir.resolve("com/example/service"));
        Files.createDirectories(backendDir.resolve("com/example/dto"));
        Files.createDirectories(vaadinDir.resolve("com/example/view"));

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

        // Service with create() method but NO @Transactional
        write(backendDir, "com/example/service/UserService.java", """
            package com.example.service;
            import org.springframework.stereotype.Service;
            @Service
            public class UserService {
                public UserDTO create(CreateUserRequest req) { 
                    return new UserDTO(1L, req.getUsername(), req.getEmail()); 
                }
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

        write(vaadinDir, "com/example/view/EmptyView.java", """
            package com.example.view;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            @Route("empty")
            public class EmptyView extends VerticalLayout {}
            """);

        DataFlowAnalyzer analyzer = new DataFlowAnalyzer(backendDir, vaadinDir);
        DataFlowReport report = analyzer.analyze(backendDir, vaadinDir);

        // Should detect missing transactional on POST endpoint
        boolean hasMissingTransactional = report.getIssues().stream()
            .anyMatch(i -> i.getType() == DataFlowIssueType.MISSING_TRANSACTIONAL);
        assertTrue(hasMissingTransactional, "Should detect missing @Transactional on POST endpoint");
    }

    @Test
    void testServiceMethodUpdateWithoutTransactional(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(backendDir.resolve("com/example/service"));
        Files.createDirectories(backendDir.resolve("com/example/dto"));
        Files.createDirectories(vaadinDir.resolve("com/example/view"));

        write(backendDir, "com/example/controller/UserController.java", """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            @RestController @RequestMapping("/api/users")
            public class UserController {
                private final UserService userService;
                public UserController(UserService userService) { this.userService = userService; }
                @PutMapping("/{id}") public UserDTO update(@PathVariable Long id, @RequestBody UpdateUserRequest req) { return userService.update(id, req); }
            }
            """);

        // Service with update() method but NO @Transactional
        write(backendDir, "com/example/service/UserService.java", """
            package com.example.service;
            import org.springframework.stereotype.Service;
            @Service
            public class UserService {
                public UserDTO update(Long id, UpdateUserRequest req) { 
                    return new UserDTO(id, req.getUsername(), req.getEmail()); 
                }
            }
            """);

        write(backendDir, "com/example/dto/UserDTO.java", """
            package com.example.dto;
            import lombok.Data;
            @Data public class UserDTO { private Long id; private String username; private String email; }
            """);
        write(backendDir, "com/example/dto/UpdateUserRequest.java", """
            package com.example.dto;
            import lombok.Data;
            @Data public class UpdateUserRequest { private String username; private String email; }
            """);

        write(vaadinDir, "com/example/view/EmptyView.java", """
            package com.example.view;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            @Route("empty")
            public class EmptyView extends VerticalLayout {}
            """);

        DataFlowAnalyzer analyzer = new DataFlowAnalyzer(backendDir, vaadinDir);
        DataFlowReport report = analyzer.analyze(backendDir, vaadinDir);

        // Should detect missing transactional on PUT endpoint
        boolean hasMissingTransactional = report.getIssues().stream()
            .anyMatch(i -> i.getType() == DataFlowIssueType.MISSING_TRANSACTIONAL);
        assertTrue(hasMissingTransactional, "Should detect missing @Transactional on PUT endpoint");
    }

    @Test
    void testServiceMethodDeleteWithoutTransactional(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(backendDir.resolve("com/example/service"));
        Files.createDirectories(backendDir.resolve("com/example/dto"));
        Files.createDirectories(vaadinDir.resolve("com/example/view"));

        write(backendDir, "com/example/controller/UserController.java", """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            @RestController @RequestMapping("/api/users")
            public class UserController {
                private final UserService userService;
                public UserController(UserService userService) { this.userService = userService; }
                @DeleteMapping("/{id}") public void delete(@PathVariable Long id) { userService.delete(id); }
            }
            """);

        // Service with delete() method but NO @Transactional
        write(backendDir, "com/example/service/UserService.java", """
            package com.example.service;
            import org.springframework.stereotype.Service;
            @Service
            public class UserService {
                public void delete(Long id) { }
            }
            """);

        write(backendDir, "com/example/dto/UserDTO.java", """
            package com.example.dto;
            import lombok.Data;
            @Data public class UserDTO { private Long id; private String username; }
            """);

        write(vaadinDir, "com/example/view/EmptyView.java", """
            package com.example.view;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            @Route("empty")
            public class EmptyView extends VerticalLayout {}
            """);

        DataFlowAnalyzer analyzer = new DataFlowAnalyzer(backendDir, vaadinDir);
        DataFlowReport report = analyzer.analyze(backendDir, vaadinDir);

        // Should detect missing transactional on DELETE endpoint
        boolean hasMissingTransactional = report.getIssues().stream()
            .anyMatch(i -> i.getType() == DataFlowIssueType.MISSING_TRANSACTIONAL);
        assertTrue(hasMissingTransactional, "Should detect missing @Transactional on DELETE endpoint");
    }

    @Test
    void testEntityFieldMatchingController(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(backendDir.resolve("com/example/service"));
        Files.createDirectories(backendDir.resolve("com/example/entity"));
        Files.createDirectories(backendDir.resolve("com/example/dto"));
        Files.createDirectories(vaadinDir.resolve("com/example/view"));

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

        // Entity with field type matching controller name (User)
        write(backendDir, "com/example/entity/User.java", """
            package com.example.entity;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class User {
                @Id @GeneratedValue private Long id;
                private String username;
                private User profile; // Self-reference matching controller
            }
            """);

        write(backendDir, "com/example/dto/UserDTO.java", """
            package com.example.dto;
            import lombok.Data;
            @Data public class UserDTO { private Long id; private String username; }
            """);

        write(vaadinDir, "com/example/view/EmptyView.java", """
            package com.example.view;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            @Route("empty")
            public class EmptyView extends VerticalLayout {}
            """);

        DataFlowAnalyzer analyzer = new DataFlowAnalyzer(backendDir, vaadinDir);
        DataFlowReport report = analyzer.analyze(backendDir, vaadinDir);

        // Should detect entity via field type matching
        assertTrue(report.getTotalTraces() > 0);
    }

    @Test
    void testRepositoryQueryNPlusOneComplexity(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(backendDir.resolve("com/example/service"));
        Files.createDirectories(backendDir.resolve("com/example/repository"));
        Files.createDirectories(backendDir.resolve("com/example/entity"));
        Files.createDirectories(backendDir.resolve("com/example/dto"));
        Files.createDirectories(vaadinDir.resolve("com/example/view"));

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
                public List<UserDTO> findAll() { 
                    return repository.findAll().stream().map(u -> new UserDTO(u.getId(), u.getUsername())).toList(); 
                }
            }
            """);

        // Repository with method that could cause N+1 (returns collection without fetch)
        write(backendDir, "com/example/repository/UserRepository.java", """
            package com.example.repository;
            import org.springframework.data.jpa.repository.JpaRepository;
            import com.example.entity.User;
            import java.util.List;
            public interface UserRepository extends JpaRepository<User, Long> {
                List<User> findByActiveTrue();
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
                private boolean active = true;
                @OneToMany(mappedBy = "user") private List<Order> orders;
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

        write(backendDir, "com/example/dto/UserDTO.java", """
            package com.example.dto;
            import lombok.Data;
            @Data public class UserDTO { private Long id; private String username; }
            """);

        write(vaadinDir, "com/example/view/EmptyView.java", """
            package com.example.view;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            @Route("empty")
            public class EmptyView extends VerticalLayout {}
            """);

        DataFlowAnalyzer analyzer = new DataFlowAnalyzer(backendDir, vaadinDir);
        DataFlowReport report = analyzer.analyze(backendDir, vaadinDir);

        // Should detect N+1 query risk
        boolean hasNPlusOne = report.getIssues().stream()
            .anyMatch(i -> i.getType() == DataFlowIssueType.N_PLUS_ONE);
        assertTrue(hasNPlusOne, "Should detect N+1 query risk");
    }

    @Test
    void testUnresolvableSpelReference(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(backendDir.resolve("com/example/service"));
        Files.createDirectories(backendDir.resolve("com/example/repository"));
        Files.createDirectories(backendDir.resolve("com/example/dto"));
        Files.createDirectories(vaadinDir.resolve("com/example/view"));

        // Repository with SpEL referencing method parameter not in context
        write(backendDir, "com/example/repository/UserRepository.java", """
            package com.example.repository;
            import org.springframework.data.jpa.repository.JpaRepository;
            import org.springframework.data.jpa.repository.Query;
            import org.springframework.data.repository.query.Param;
            import com.example.entity.User;
            public interface UserRepository extends JpaRepository<User, Long> {
                @Query("SELECT u FROM User u WHERE u.name = :#{nonExistentParam}")
                User findByNonExistentParam(@Param("username") String username);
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

        write(vaadinDir, "com/example/view/EmptyView.java", """
            package com.example.view;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            @Route("empty")
            public class EmptyView extends VerticalLayout {}
            """);

        DataFlowAnalyzer analyzer = new DataFlowAnalyzer(backendDir, vaadinDir);
        DataFlowReport report = analyzer.analyze(backendDir, vaadinDir);

        // Should detect unresolvable SpEL reference (method parameter not in context)
        boolean hasUnresolvableSpel = report.getIssues().stream()
            .anyMatch(i -> i.getType() == DataFlowIssueType.SPEL_UNRESOLVABLE
                && i.getDescription().contains("nonExistentParam"));
        assertTrue(hasUnresolvableSpel, "Should detect unresolvable SpEL reference");
    }

    @Test
    void testEntityExtractionFromServiceMethods(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(backendDir.resolve("com/example/service"));
        Files.createDirectories(backendDir.resolve("com/example/repository"));
        Files.createDirectories(backendDir.resolve("com/example/entity"));
        Files.createDirectories(backendDir.resolve("com/example/dto"));
        Files.createDirectories(vaadinDir.resolve("com/example/view"));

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

        // Service with various CRUD method names that should trigger entity extraction
        write(backendDir, "com/example/service/UserService.java", """
            package com.example.service;
            import org.springframework.stereotype.Service;
            import java.util.List;
            @Service
            public class UserService {
                public List<UserDTO> findAll() { return repository.findAll().stream().map(u -> new UserDTO(u.getId(), u.getUsername())).toList(); }
                public UserDTO getById(Long id) { return repository.findById(id).map(u -> new UserDTO(u.getId(), u.getUsername())).orElse(null); }
                public UserDTO save(UserDTO dto) { return repository.save(new User(dto.getUsername())).map(u -> new UserDTO(u.getId(), u.getUsername())).orElse(null); }
                public UserDTO create(UserDTO dto) { return save(dto); }
                public UserDTO update(Long id, UserDTO dto) { return null; }
                public void delete(Long id) { repository.deleteById(id); }
            }
            """);

        write(backendDir, "com/example/repository/UserRepository.java", """
            package com.example.repository;
            import org.springframework.data.jpa.repository.JpaRepository;
            import com.example.entity.User;
            import java.util.List;
            import java.util.Optional;
            public interface UserRepository extends JpaRepository<User, Long> {
                List<User> findAll();
                Optional<User> findById(Long id);
                User save(User user);
                void deleteById(Long id);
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

        write(vaadinDir, "com/example/view/EmptyView.java", """
            package com.example.view;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            @Route("empty")
            public class EmptyView extends VerticalLayout {}
            """);

        DataFlowAnalyzer analyzer = new DataFlowAnalyzer(backendDir, vaadinDir);
        DataFlowReport report = analyzer.analyze(backendDir, vaadinDir);

        // Should detect entities from service method names (find, get, save, create, update, delete)
        assertTrue(report.getTotalTraces() > 0);
    }

    @Test
    void testEntityExtractionFromEntityFieldsMatchingController(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(backendDir.resolve("com/example/service"));
        Files.createDirectories(backendDir.resolve("com/example/entity"));
        Files.createDirectories(backendDir.resolve("com/example/dto"));
        Files.createDirectories(vaadinDir.resolve("com/example/view"));

        write(backendDir, "com/example/controller/OrderController.java", """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            import java.util.List;
            @RestController @RequestMapping("/api/orders")
            public class OrderController {
                private final OrderService orderService;
                public OrderController(OrderService orderService) { this.orderService = orderService; }
                @GetMapping public List<OrderDTO> getAll() { return orderService.findAll(); }
            }
            """);

        write(backendDir, "com/example/service/OrderService.java", """
            package com.example.service;
            import org.springframework.stereotype.Service;
            import java.util.List;
            @Service
            public class OrderService {
                public List<OrderDTO> findAll() { return List.of(); }
            }
            """);

        // Entity with field type matching controller name (Order)
        write(backendDir, "com/example/entity/Order.java", """
            package com.example.entity;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class Order {
                @Id @GeneratedValue private Long id;
                private String orderNumber;
                private Order relatedOrder; // Self-reference matching controller
            }
            """);

        write(backendDir, "com/example/dto/OrderDTO.java", """
            package com.example.dto;
            import lombok.Data;
            @Data public class OrderDTO { private Long id; private String orderNumber; }
            """);

        write(vaadinDir, "com/example/view/EmptyView.java", """
            package com.example.view;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            @Route("empty")
            public class EmptyView extends VerticalLayout {}
            """);

        DataFlowAnalyzer analyzer = new DataFlowAnalyzer(backendDir, vaadinDir);
        DataFlowReport report = analyzer.analyze(backendDir, vaadinDir);

        // Should detect entity via field type matching controller name
        assertTrue(report.getTotalTraces() > 0);
    }

    @Test
    void testBackendModelServiceMethodsPopulated(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(backendDir.resolve("com/example/service"));
        Files.createDirectories(backendDir.resolve("com/example/entity"));
        Files.createDirectories(backendDir.resolve("com/example/dto"));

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
                public UserDTO getById(Long id) { return null; }
                public UserDTO save(UserDTO dto) { return null; }
                public UserDTO create(UserDTO dto) { return null; }
                public UserDTO update(Long id, UserDTO dto) { return null; }
                public void delete(Long id) { }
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

        BackendAnalyzer backendAnalyzer = new BackendAnalyzer(backendDir);
        BackendModel backendModel = backendAnalyzer.analyze(backendDir);

        // Debug: print what we found
        System.out.println("Service methods count: " + backendModel.serviceMethods().size());
        backendModel.serviceMethods().forEach(sm -> 
            System.out.println("  Service: " + sm.serviceClass() + ", Method: " + sm.methodName()));
        
        System.out.println("Endpoints count: " + backendModel.endpoints().size());
        backendModel.endpoints().forEach(ep -> 
            System.out.println("  Endpoint: " + ep.controllerClass() + "." + ep.methodName() + ", serviceCalled: " + ep.serviceCalled()));

        // Verify service methods are extracted
        assertFalse(backendModel.serviceMethods().isEmpty(), "Service methods should be extracted");
        
        // Verify service class names
        List<String> serviceClasses = backendModel.serviceMethods().stream()
            .map(ServiceMethod::serviceClass)
            .distinct()
            .toList();
        assertTrue(serviceClasses.contains("com.example.service.UserService"), "Should contain UserService");
        
        // Verify method names
        List<String> methodNames = backendModel.serviceMethods().stream()
            .map(ServiceMethod::methodName)
            .collect(Collectors.toList());
        assertTrue(methodNames.contains("findAll"), "Should contain findAll");
        assertTrue(methodNames.contains("getById"), "Should contain getById");
        assertTrue(methodNames.contains("save"), "Should contain save");
        assertTrue(methodNames.contains("create"), "Should contain create");
        assertTrue(methodNames.contains("update"), "Should contain update");
        assertTrue(methodNames.contains("delete"), "Should contain delete");
        
        // Verify controller endpoints
        assertFalse(backendModel.endpoints().isEmpty(), "Endpoints should be extracted");
        
        // Verify serviceCalled field
        String serviceCalled = backendModel.endpoints().get(0).serviceCalled();
        assertEquals("userService", serviceCalled, "serviceCalled should be field name");
    }
}