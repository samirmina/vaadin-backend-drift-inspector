package com.backendmcp.dataflow;

import com.backendmcp.backend.BackendAnalyzer;
import com.backendmcp.backend.BackendModel;
import com.backendmcp.backend.ControllerEndpoint;
import com.backendmcp.backend.ServiceMethod;
import com.backendmcp.backend.RepositoryMethod;
import com.backendmcp.backend.EntityField;
import com.backendmcp.backend.DtoDefinition;
import com.backendmcp.backend.DtoField;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class TaintTrackerCoverageTest {

    private void write(Path base, String path, String content) throws Exception {
        Files.createDirectories(base.resolve(path).getParent());
        Files.writeString(base.resolve(path), content);
    }

    @Test
    void testTaintTrackerControllerParameterToRepository(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(backendDir.resolve("com/example/service"));
        Files.createDirectories(backendDir.resolve("com/example/repository"));
        Files.createDirectories(backendDir.resolve("com/example/entity"));

        write(backendDir, "com/example/controller/UserController.java", """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            import java.util.List;
            @RestController @RequestMapping("/api/users")
            public class UserController {
                private final UserService userService;
                public UserController(UserService userService) { this.userService = userService; }
                @PostMapping public UserDTO create(@RequestBody CreateUserRequest req) { return userService.create(req); }
                @GetMapping("/{id}") public UserDTO getById(@PathVariable Long id) { return userService.findById(id); }
                @GetMapping public List<UserDTO> search(@RequestParam String q) { return userService.search(q); }
            }
            """);

        write(backendDir, "com/example/service/UserService.java", """
            package com.example.service;
            import org.springframework.stereotype.Service;
            import java.util.List;
            @Service
            public class UserService {
                public UserDTO create(CreateUserRequest req) { return repository.save(new User(req.getUsername(), req.getEmail())); }
                public UserDTO findById(Long id) { return repository.findById(id).orElse(null); }
                public List<UserDTO> search(String q) { return repository.findByUsernameContaining(q); }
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
                Optional<User> findById(Long id);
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
                public User(String username, String email) { this.username = username; this.email = email; }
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

        BackendModel model = new BackendAnalyzer(backendDir).analyze(backendDir);
        TaintTrackerImpl tracker = new TaintTrackerImpl();
        List<TaintPath> paths = tracker.trace(model);

        assertTrue(paths.size() > 0, "Should find taint paths from controller to repository");
        
        // Check for different source types
        boolean hasRequestBody = paths.stream().anyMatch(p -> p.source().origin() == TaintSource.TaintOrigin.CONTROLLER_REQUEST_BODY);
        boolean hasPathVariable = paths.stream().anyMatch(p -> p.source().origin() == TaintSource.TaintOrigin.CONTROLLER_PATH_VARIABLE);
        boolean hasRequestParam = paths.stream().anyMatch(p -> p.source().origin() == TaintSource.TaintOrigin.CONTROLLER_REQUEST_PARAM);
        
        assertTrue(hasRequestBody || hasPathVariable || hasRequestParam, "Should have controller sources");
        
        // Check for sink types
        boolean hasSqlFragment = paths.stream().anyMatch(p -> p.sink().kind() == TaintSink.SinkKind.SQL_FRAGMENT);
        boolean hasJpaQueryMethod = paths.stream().anyMatch(p -> p.sink().kind() == TaintSink.SinkKind.JPA_QUERY_METHOD);
        boolean hasNativeQuery = paths.stream().anyMatch(p -> p.sink().kind() == TaintSink.SinkKind.NATIVE_QUERY);
        
        assertTrue(hasSqlFragment || hasJpaQueryMethod || hasNativeQuery, "Should have repository sinks");
    }

    @Test
    void testTaintTrackerSpelExpressionSources(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Files.createDirectories(backendDir.resolve("com/example/repository"));
        Files.createDirectories(backendDir.resolve("com/example/entity"));
        Files.createDirectories(backendDir.resolve("com/example/security"));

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
            public class Role { public static final String ADMIN = "ADMIN"; }
            """);

        BackendModel model = new BackendAnalyzer(backendDir).analyze(backendDir);
        TaintTrackerImpl tracker = new TaintTrackerImpl();
        List<TaintPath> paths = tracker.trace(model);

        boolean hasSpelSource = paths.stream().anyMatch(p -> p.source().origin() == TaintSource.TaintOrigin.SPEL_EXPRESSION);
        assertTrue(hasSpelSource, "Should find SpEL expression sources");
    }

    @Test
    void testTaintTrackerNativeQuerySinks(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Files.createDirectories(backendDir.resolve("com/example/repository"));
        Files.createDirectories(backendDir.resolve("com/example/entity"));

        write(backendDir, "com/example/repository/UserRepository.java", """
            package com.example.repository;
            import org.springframework.data.jpa.repository.JpaRepository;
            import org.springframework.data.jpa.repository.Query;
            import org.springframework.data.jpa.repository.Modifying;
            import com.example.entity.User;
            import java.util.List;
            public interface UserRepository extends JpaRepository<User, Long> {
                @Query(value = "SELECT * FROM users WHERE active = true", nativeQuery = true)
                List<User> findActiveUsers();
                @Modifying
                @Query(value = "UPDATE users SET active = false WHERE id = ?1", nativeQuery = true)
                void deactivateUser(Long id);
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

        BackendModel model = new BackendAnalyzer(backendDir).analyze(backendDir);
        TaintTrackerImpl tracker = new TaintTrackerImpl();
        List<TaintPath> paths = tracker.trace(model);

        boolean hasNativeQuerySink = paths.stream().anyMatch(p -> p.sink().kind() == TaintSink.SinkKind.NATIVE_QUERY);
        assertTrue(hasNativeQuerySink, "Should find native query sinks");
    }

    @Test
    void testTaintTrackerServiceMethodParameters(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Files.createDirectories(backendDir.resolve("com/example/service"));
        Files.createDirectories(backendDir.resolve("com/example/repository"));
        Files.createDirectories(backendDir.resolve("com/example/entity"));

        write(backendDir, "com/example/service/UserService.java", """
            package com.example.service;
            import org.springframework.stereotype.Service;
            import java.util.List;
            @Service
            public class UserService {
                public void processUser(String username, String email, Long id) {
                    repository.findByUsername(username);
                    repository.findByEmail(email);
                    repository.findById(id);
                }
            }
            """);

        write(backendDir, "com/example/repository/UserRepository.java", """
            package com.example.repository;
            import org.springframework.data.jpa.repository.JpaRepository;
            import com.example.entity.User;
            import java.util.Optional;
            public interface UserRepository extends JpaRepository<User, Long> {
                List<User> findByUsername(String username);
                Optional<User> findByEmail(String email);
                Optional<User> findById(Long id);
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

        BackendModel model = new BackendAnalyzer(backendDir).analyze(backendDir);
        TaintTrackerImpl tracker = new TaintTrackerImpl();
        List<TaintPath> paths = tracker.traceFromService(
            model.serviceMethods().stream().filter(s -> s.methodName().equals("processUser")).findFirst().orElseThrow(),
            model
        );

        boolean hasServiceParameterSource = paths.stream()
            .anyMatch(p -> p.source().origin() == TaintSource.TaintOrigin.SERVICE_METHOD_PARAMETER);
        assertTrue(hasServiceParameterSource, "Should trace from service method parameters");
    }

    @Test
    void testTaintTrackerGetSourcesByComponent(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(backendDir.resolve("com/example/service"));
        Files.createDirectories(backendDir.resolve("com/example/repository"));
        Files.createDirectories(backendDir.resolve("com/example/entity"));

        write(backendDir, "com/example/controller/UserController.java", """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            @RestController @RequestMapping("/api/users")
            public class UserController {
                private final UserService userService;
                public UserController(UserService userService) { this.userService = userService; }
                @PostMapping public void create(@RequestBody CreateUserRequest req) { userService.create(req); }
            }
            """);

        write(backendDir, "com/example/service/UserService.java", """
            package com.example.service;
            import org.springframework.stereotype.Service;
            @Service
            public class UserService {
                public void create(CreateUserRequest req) { repository.save(new User(req.getUsername(), req.getEmail())); }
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
                public User(String u, String e) { username = u; email = e; }
            }
            """);

        write(backendDir, "com/example/dto/CreateUserRequest.java", """
            package com.example.dto;
            import lombok.Data;
            @Data public class CreateUserRequest { private String username; private String email; }
            """);

        BackendModel model = new BackendAnalyzer(backendDir).analyze(backendDir);
        TaintTrackerImpl tracker = new TaintTrackerImpl();
        
        var sourcesByComponent = tracker.getSourcesByComponent(model);
        assertFalse(sourcesByComponent.isEmpty(), "Should have sources by component");
        
        var sinksByComponent = tracker.getSinksByComponent(model);
        // Sinks may be empty if no repository methods with parameters are found
        // Just verify the method runs without error
        assertNotNull(sinksByComponent);
    }

    @Test
    void testTaintTrackerMultiplePathVariables(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(backendDir.resolve("com/example/service"));
        Files.createDirectories(backendDir.resolve("com/example/repository"));
        Files.createDirectories(backendDir.resolve("com/example/entity"));

        write(backendDir, "com/example/controller/OrderController.java", """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            @RestController @RequestMapping("/api/orders")
            public class OrderController {
                private final OrderService orderService;
                public OrderController(OrderService orderService) { this.orderService = orderService; }
                @GetMapping("/{orderId}/items/{itemId}") public void getItem(@PathVariable Long orderId, @PathVariable Long itemId) { orderService.getItem(orderId, itemId); }
            }
            """);

        write(backendDir, "com/example/service/OrderService.java", """
            package com.example.service;
            import org.springframework.stereotype.Service;
            @Service
            public class OrderService {
                public void getItem(Long orderId, Long itemId) { repository.findById(orderId); repository.findById(itemId); }
            }
            """);

        write(backendDir, "com/example/repository/OrderRepository.java", """
            package com.example.repository;
            import org.springframework.data.jpa.repository.JpaRepository;
            import com.example.entity.Order;
            import java.util.Optional;
            public interface OrderRepository extends JpaRepository<Order, Long> {
                Optional<Order> findById(Long id);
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

        BackendModel model = new BackendAnalyzer(backendDir).analyze(backendDir);
        TaintTrackerImpl tracker = new TaintTrackerImpl();
        List<TaintPath> paths = tracker.trace(model);

        long pathVarSources = paths.stream()
            .filter(p -> p.source().origin() == TaintSource.TaintOrigin.CONTROLLER_PATH_VARIABLE)
            .count();
        assertTrue(pathVarSources >= 2, "Should extract multiple path variables as separate sources");
    }

    @Test
    void testTaintTrackerRiskLevelAssignment(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(backendDir.resolve("com/example/service"));
        Files.createDirectories(backendDir.resolve("com/example/repository"));
        Files.createDirectories(backendDir.resolve("com/example/entity"));

        write(backendDir, "com/example/controller/UserController.java", """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            @RestController @RequestMapping("/api/users")
            public class UserController {
                private final UserService userService;
                public UserController(UserService userService) { this.userService = userService; }
                @PostMapping public void create(@RequestBody CreateUserRequest req) { userService.create(req); }
            }
            """);

        write(backendDir, "com/example/service/UserService.java", """
            package com.example.service;
            import org.springframework.stereotype.Service;
            @Service
            public class UserService {
                public void create(CreateUserRequest req) { repository.save(new User(req.getUsername(), req.getEmail())); }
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
                public User(String u, String e) { username = u; email = e; }
            }
            """);

        write(backendDir, "com/example/dto/CreateUserRequest.java", """
            package com.example.dto;
            import lombok.Data;
            @Data public class CreateUserRequest { private String username; private String email; }
            """);

        BackendModel model = new BackendAnalyzer(backendDir).analyze(backendDir);
        TaintTrackerImpl tracker = new TaintTrackerImpl();
        List<TaintPath> paths = tracker.trace(model);

        for (TaintPath path : paths) {
            assertNotNull(path.riskLevel(), "Risk level should be set");
            assertTrue(List.of("LOW", "MEDIUM", "HIGH", "CRITICAL").contains(path.riskLevel()), "Risk level should be valid");
        }
    }

@Test
    void testTaintTrackerCompletePathSteps(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(backendDir.resolve("com/example/service"));
        Files.createDirectories(backendDir.resolve("com/example/repository"));
        Files.createDirectories(backendDir.resolve("com/example/entity"));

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
                public void create(CreateUserRequest req) { repository.save(new User(req.getUsername(), req.getEmail())); }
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
            @Data public class CreateUserRequest { private String username; private String email; }
            """);

        BackendModel model = new BackendAnalyzer(backendDir).analyze(backendDir);
        TaintTrackerImpl tracker = new TaintTrackerImpl();
        List<TaintPath> paths = tracker.trace(model);

        for (TaintPath path : paths) {
            assertNotNull(path.steps(), "Path should have steps");
            for (TaintPath.TaintStep step : path.steps()) {
                assertNotNull(step.fromComponent(), "Step should have fromComponent");
                assertNotNull(step.toComponent(), "Step should have toComponent");
                assertNotNull(step.methodName(), "Step should have methodName");
                assertNotNull(step.parameterName(), "Step should have parameterName");
                assertNotNull(step.dataTransformation(), "Step should have dataTransformation");
            }
        }
    }

    @Test
    void testTaintTrackerSpecificationQueryType(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Files.createDirectories(backendDir.resolve("com/example/repository"));
        Files.createDirectories(backendDir.resolve("com/example/entity"));

        // Repository with Specification return type
        write(backendDir, "com/example/repository/UserRepository.java", """
            package com.example.repository;
            import org.springframework.data.jpa.repository.JpaRepository;
            import org.springframework.data.jpa.domain.Specification;
            import com.example.entity.User;
            public interface UserRepository extends JpaRepository<User, Long> {
                Specification<User> findBySpec(Specification<User> spec);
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

        BackendModel model = new BackendAnalyzer(backendDir).analyze(backendDir);
        TaintTrackerImpl tracker = new TaintTrackerImpl();
        var sinksByComponent = tracker.getSinksByComponent(model);
        
        // Should have sinks for Specification query type
        assertFalse(sinksByComponent.isEmpty(), "Should have sinks for Specification query");
        boolean hasRepoQueryParamSink = sinksByComponent.values().stream()
            .flatMap(List::stream)
            .anyMatch(s -> s.kind() == TaintSink.SinkKind.REPOSITORY_QUERY_PARAMETER);
        assertTrue(hasRepoQueryParamSink, "Should have REPOSITORY_QUERY_PARAMETER sink for Specification");
    }

    @Test
    void testTaintTrackerEntityGraphQueryType(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Files.createDirectories(backendDir.resolve("com/example/repository"));
        Files.createDirectories(backendDir.resolve("com/example/entity"));

        // Repository with @EntityGraph annotation
        write(backendDir, "com/example/repository/UserRepository.java", """
            package com.example.repository;
            import org.springframework.data.jpa.repository.JpaRepository;
            import org.springframework.data.jpa.repository.EntityGraph;
            import com.example.entity.User;
            import java.util.List;
            public interface UserRepository extends JpaRepository<User, Long> {
                @EntityGraph(attributePaths = {"orders", "profile"})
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

        BackendModel model = new BackendAnalyzer(backendDir).analyze(backendDir);
        TaintTrackerImpl tracker = new TaintTrackerImpl();
        var sinksByComponent = tracker.getSinksByComponent(model);
        
        // Should have sinks for EntityGraph query type
        assertFalse(sinksByComponent.isEmpty(), "Should have sinks for EntityGraph query");
        boolean hasEntityGraphSink = sinksByComponent.values().stream()
            .flatMap(List::stream)
            .anyMatch(s -> s.kind() == TaintSink.SinkKind.ENTITY_GRAPH_ATTRIBUTE);
        assertTrue(hasEntityGraphSink, "Should have ENTITY_GRAPH_ATTRIBUTE sink for EntityGraph");
    }

    @Test
    void testTaintTrackerQueryByExampleQueryType(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Files.createDirectories(backendDir.resolve("com/example/repository"));
        Files.createDirectories(backendDir.resolve("com/example/entity"));

        // Repository with Example in return type (QueryByExample)
        write(backendDir, "com/example/repository/UserRepository.java", """
            package com.example.repository;
            import org.springframework.data.jpa.repository.JpaRepository;
            import org.springframework.data.domain.Example;
            import com.example.entity.User;
            import java.util.List;
            public interface UserRepository extends JpaRepository<User, Long> {
                Example<User> findByExample(Example<User> example);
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

        BackendModel model = new BackendAnalyzer(backendDir).analyze(backendDir);
        TaintTrackerImpl tracker = new TaintTrackerImpl();
        var sinksByComponent = tracker.getSinksByComponent(model);
        
        // Should have sinks for QueryByExample query type
        assertFalse(sinksByComponent.isEmpty(), "Should have sinks for QueryByExample query");
        boolean hasRepoQueryParamSink = sinksByComponent.values().stream()
            .flatMap(List::stream)
            .anyMatch(s -> s.kind() == TaintSink.SinkKind.REPOSITORY_QUERY_PARAMETER);
        assertTrue(hasRepoQueryParamSink, "Should have REPOSITORY_QUERY_PARAMETER sink for QueryByExample");
    }

    @Test
    void testTaintTrackerDeleteQueryType(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Files.createDirectories(backendDir.resolve("com/example/repository"));
        Files.createDirectories(backendDir.resolve("com/example/entity"));

        // Repository with @Modifying @Query (DELETE/UPDATE) - treated as DELETE_QUERY
        write(backendDir, "com/example/repository/UserRepository.java", """
            package com.example.repository;
            import org.springframework.data.jpa.repository.JpaRepository;
            import org.springframework.data.jpa.repository.Query;
            import org.springframework.data.jpa.repository.Modifying;
            import org.springframework.data.repository.query.Param;
            import com.example.entity.User;
            public interface UserRepository extends JpaRepository<User, Long> {
                @Modifying
                @Query("DELETE FROM User u WHERE u.username = :username")
                void deleteByUsername(@Param("username") String username);
                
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
                private boolean active;
            }
            """);

        BackendModel model = new BackendAnalyzer(backendDir).analyze(backendDir);
        TaintTrackerImpl tracker = new TaintTrackerImpl();
        var sinksByComponent = tracker.getSinksByComponent(model);
        
        // Should have sinks for DeleteQuery type
        assertFalse(sinksByComponent.isEmpty(), "Should have sinks for DeleteQuery");
        boolean hasSqlFragmentSink = sinksByComponent.values().stream()
            .flatMap(List::stream)
            .anyMatch(s -> s.kind() == TaintSink.SinkKind.SQL_FRAGMENT);
        assertTrue(hasSqlFragmentSink, "Should have SQL_FRAGMENT sink for DeleteQuery");
    }

    @Test
    void testTaintTrackerGetSinksByComponentWithParameters(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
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
                @PostMapping public void create(@RequestBody CreateUserRequest req) { userService.create(req); }
            }
            """);

        write(backendDir, "com/example/service/UserService.java", """
            package com.example.service;
            import org.springframework.stereotype.Service;
            @Service
            public class UserService {
                public void create(CreateUserRequest req) { repository.save(new User(req.getUsername(), req.getEmail())); }
            }
            """);

        // Repository with parameterized methods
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
                Optional<User> findById(Long id);
                @Query("SELECT u FROM User u WHERE u.email = :email")
                User findByEmail(@Param("email") String email);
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

        write(backendDir, "com/example/dto/CreateUserRequest.java", """
            package com.example.dto;
            import lombok.Data;
            @Data public class CreateUserRequest { private String username; private String email; }
            """);

        BackendModel model = new BackendAnalyzer(backendDir).analyze(backendDir);
        TaintTrackerImpl tracker = new TaintTrackerImpl();
        var sinksByComponent = tracker.getSinksByComponent(model);
        
        // Should have sinks for repository methods with parameters
        assertFalse(sinksByComponent.isEmpty(), "Should have sinks for repository methods");
        
        long totalSinks = sinksByComponent.values().stream().mapToLong(List::size).sum();
        assertTrue(totalSinks > 0, "Should have at least one sink per parameterized method");
    }

    @Test
    void testTaintTrackerNamedQuerySinkKind() {
        // Direct test with manually constructed RepositoryMethod for NAMED_QUERY
        RepositoryMethod namedQueryMethod = new RepositoryMethod(
            "com.example.repository.UserRepository",
            "findByNamedQuery",
            "List<User>",
            List.of("String"),
            List.of("name"),
            RepositoryMethod.QueryType.NAMED_QUERY,
            "User.findByName",
            false,
            false,
            "",
            List.of(),
            Optional.empty()
        );
        
        TaintTrackerImpl tracker = new TaintTrackerImpl();
        List<TaintSink> sinks = tracker.extractRepositorySinks(namedQueryMethod);
        
        assertFalse(sinks.isEmpty(), "Should create sinks for NAMED_QUERY");
        boolean hasRepoQueryParamSink = sinks.stream()
            .anyMatch(s -> s.kind() == TaintSink.SinkKind.REPOSITORY_QUERY_PARAMETER);
        assertTrue(hasRepoQueryParamSink, "Should have REPOSITORY_QUERY_PARAMETER sink for NAMED_QUERY");
    }

    @Test
    void testTaintTrackerDeleteQuerySinkKind() {
        // Direct test with manually constructed RepositoryMethod for DELETE_QUERY
        RepositoryMethod deleteQueryMethod = new RepositoryMethod(
            "com.example.repository.UserRepository",
            "deleteByUsername",
            "void",
            List.of("String"),
            List.of("username"),
            RepositoryMethod.QueryType.DELETE_QUERY,
            "DELETE FROM User u WHERE u.username = :username",
            true,
            false,
            "",
            List.of(),
            Optional.empty()
        );
        
        TaintTrackerImpl tracker = new TaintTrackerImpl();
        List<TaintSink> sinks = tracker.extractRepositorySinks(deleteQueryMethod);
        
        assertFalse(sinks.isEmpty(), "Should create sinks for DELETE_QUERY");
        boolean hasSqlFragmentSink = sinks.stream()
            .anyMatch(s -> s.kind() == TaintSink.SinkKind.SQL_FRAGMENT);
        assertTrue(hasSqlFragmentSink, "Should have SQL_FRAGMENT sink for DELETE_QUERY");
    }

    @Test
    void testTaintTrackerControllerNoServiceCalled(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(backendDir.resolve("com/example/service"));
        Files.createDirectories(backendDir.resolve("com/example/repository"));
        Files.createDirectories(backendDir.resolve("com/example/entity"));

        // Controller with NO service field (serviceCalled will be null/empty)
        write(backendDir, "com/example/controller/StandaloneController.java", """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            @RestController @RequestMapping("/api/standalone")
            public class StandaloneController {
                @GetMapping public String hello() { return "hello"; }
                @PostMapping public String echo(@RequestBody String body) { return body; }
            }
            """);

        write(backendDir, "com/example/entity/Dummy.java", """
            package com.example.entity;
            import jakarta.persistence.*;
            @Entity public class Dummy { @Id @GeneratedValue private Long id; }
            """);

        BackendModel model = new BackendAnalyzer(backendDir).analyze(backendDir);
        TaintTrackerImpl tracker = new TaintTrackerImpl();
        List<TaintPath> paths = tracker.trace(model);

        // Should still find paths from controller sources (even without service)
        boolean hasControllerSources = paths.stream()
            .anyMatch(p -> p.source().origin() == TaintSource.TaintOrigin.CONTROLLER_REQUEST_BODY
                || p.source().origin() == TaintSource.TaintOrigin.CONTROLLER_PATH_VARIABLE
                || p.source().origin() == TaintSource.TaintOrigin.CONTROLLER_REQUEST_PARAM);
        assertTrue(hasControllerSources || paths.isEmpty(), "Should handle controller with no service");
    }

    @Test
    void testTaintTrackerServiceMatchingByClassName(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(backendDir.resolve("com/example/service"));
        Files.createDirectories(backendDir.resolve("com/example/repository"));
        Files.createDirectories(backendDir.resolve("com/example/entity"));

        // serviceCalled matches full class name
        write(backendDir, "com/example/controller/UserController.java", """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            @RestController @RequestMapping("/api/users")
            public class UserController {
                private final com.example.service.UserService userService;
                public UserController(com.example.service.UserService userService) { this.userService = userService; }
                @PostMapping public void create(@RequestBody CreateUserRequest req) { userService.create(req); }
            }
            """);

        write(backendDir, "com/example/service/UserService.java", """
            package com.example.service;
            import org.springframework.stereotype.Service;
            @Service
            public class UserService {
                public void create(CreateUserRequest req) { repository.save(new User(req.getUsername(), req.getEmail())); }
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
                Optional<User> findById(Long id);
                User save(User user);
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

        write(backendDir, "com/example/dto/CreateUserRequest.java", """
            package com.example.dto;
            import lombok.Data;
            @Data public class CreateUserRequest { private String username; private String email; }
            """);

        BackendModel model = new BackendAnalyzer(backendDir).analyze(backendDir);
        TaintTrackerImpl tracker = new TaintTrackerImpl();
        List<TaintPath> paths = tracker.trace(model);

        // Should find paths via full class name match (svc.serviceClass().equals(serviceCalled))
        assertTrue(paths.size() > 0, "Should find taint paths when serviceCalled matches full class name");
    }

    @Test
    void testTaintTrackerServiceMatchingByContains(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(backendDir.resolve("com/example/service"));
        Files.createDirectories(backendDir.resolve("com/example/repository"));
        Files.createDirectories(backendDir.resolve("com/example/entity"));

        // serviceCalled is a substring of the class name
        write(backendDir, "com/example/controller/UserController.java", """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            @RestController @RequestMapping("/api/users")
            public class UserController {
                private final UserService userService;
                public UserController(UserService userService) { this.userService = userService; }
                @PostMapping public void create(@RequestBody CreateUserRequest req) { userService.create(req); }
            }
            """);

        write(backendDir, "com/example/service/UserService.java", """
            package com.example.service;
            import org.springframework.stereotype.Service;
            @Service
            public class UserService {
                public void create(CreateUserRequest req) { repository.save(new User(req.getUsername(), req.getEmail())); }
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
                Optional<User> findById(Long id);
                User save(User user);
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

        write(backendDir, "com/example/dto/CreateUserRequest.java", """
            package com.example.dto;
            import lombok.Data;
            @Data public class CreateUserRequest { private String username; private String email; }
            """);

        BackendModel model = new BackendAnalyzer(backendDir).analyze(backendDir);
        TaintTrackerImpl tracker = new TaintTrackerImpl();
        List<TaintPath> paths = tracker.trace(model);

        // Should find paths via contains match (svc.serviceClass().contains(serviceCalled))
        assertTrue(paths.size() > 0, "Should find taint paths when serviceCalled contains in class name");
    }

    @Test
    void testTaintTrackerServiceMatchingBySimpleName(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(backendDir.resolve("com/example/service"));
        Files.createDirectories(backendDir.resolve("com/example/repository"));
        Files.createDirectories(backendDir.resolve("com/example/entity"));

        // serviceCalled matches simple class name (ignore case)
        write(backendDir, "com/example/controller/UserController.java", """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            @RestController @RequestMapping("/api/users")
            public class UserController {
                private final UserService userService;
                public UserController(UserService userService) { this.userService = userService; }
                @PostMapping public void create(@RequestBody CreateUserRequest req) { userService.create(req); }
            }
            """);

        write(backendDir, "com/example/service/UserService.java", """
            package com.example.service;
            import org.springframework.stereotype.Service;
            @Service
            public class UserService {
                public void create(CreateUserRequest req) { repository.save(new User(req.getUsername(), req.getEmail())); }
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
                Optional<User> findById(Long id);
                User save(User user);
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

        write(backendDir, "com/example/dto/CreateUserRequest.java", """
            package com.example.dto;
            import lombok.Data;
            @Data public class CreateUserRequest { private String username; private String email; }
            """);

        BackendModel model = new BackendAnalyzer(backendDir).analyze(backendDir);
        TaintTrackerImpl tracker = new TaintTrackerImpl();
        List<TaintPath> paths = tracker.trace(model);

        // Should find paths via simple name match (simpleServiceName.equalsIgnoreCase(serviceCalled))
        assertTrue(paths.size() > 0, "Should find taint paths when serviceCalled matches simple name");
    }

    @Test
    void testTaintTrackerServiceMatchingByFieldName(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(backendDir.resolve("com/example/service"));
        Files.createDirectories(backendDir.resolve("com/example/repository"));
        Files.createDirectories(backendDir.resolve("com/example/entity"));

        // serviceCalled matches field name (camelCase) - "userService" not "UserService"
        write(backendDir, "com/example/controller/UserController.java", """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            @RestController @RequestMapping("/api/users")
            public class UserController {
                private final UserService userService; // field name is userService (camelCase)
                public UserController(UserService userService) { this.userService = userService; }
                @PostMapping public void create(@RequestBody CreateUserRequest req) { userService.create(req); }
            }
            """);

        write(backendDir, "com/example/service/UserService.java", """
            package com.example.service;
            import org.springframework.stereotype.Service;
            @Service
            public class UserService {
                public void create(CreateUserRequest req) { repository.save(new User(req.getUsername(), req.getEmail())); }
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
                Optional<User> findById(Long id);
                User save(User user);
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

        write(backendDir, "com/example/dto/CreateUserRequest.java", """
            package com.example.dto;
            import lombok.Data;
            @Data public class CreateUserRequest { private String username; private String email; }
            """);

        BackendModel model = new BackendAnalyzer(backendDir).analyze(backendDir);
        TaintTrackerImpl tracker = new TaintTrackerImpl();
        List<TaintPath> paths = tracker.trace(model);

        // Should find paths via field name match (fieldName.equals(serviceCalled))
        assertTrue(paths.size() > 0, "Should find taint paths when serviceCalled matches field name");
    }

    @Test
    void testTaintTrackerRepositoryMatchingByExpectedRepoName(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(backendDir.resolve("com/example/service"));
        Files.createDirectories(backendDir.resolve("com/example/repository"));
        Files.createDirectories(backendDir.resolve("com/example/entity"));

        // Repository interface name matches expected pattern: UserService -> UserRepository
        write(backendDir, "com/example/controller/UserController.java", """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            @RestController @RequestMapping("/api/users")
            public class UserController {
                private final UserService userService;
                public UserController(UserService userService) { this.userService = userService; }
                @PostMapping public void create(@RequestBody CreateUserRequest req) { userService.create(req); }
            }
            """);

        write(backendDir, "com/example/service/UserService.java", """
            package com.example.service;
            import org.springframework.stereotype.Service;
            @Service
            public class UserService {
                public void create(CreateUserRequest req) { repository.save(new User(req.getUsername(), req.getEmail())); }
            }
            """);

        // Repository name is UserRepository (matches expectedRepoName = UserService.replace("Service", "Repository"))
        write(backendDir, "com/example/repository/UserRepository.java", """
            package com.example.repository;
            import org.springframework.data.jpa.repository.JpaRepository;
            import com.example.entity.User;
            import java.util.List;
            import java.util.Optional;
            public interface UserRepository extends JpaRepository<User, Long> {
                List<User> findByUsername(String username);
                Optional<User> findById(Long id);
                User save(User user);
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

        write(backendDir, "com/example/dto/CreateUserRequest.java", """
            package com.example.dto;
            import lombok.Data;
            @Data public class CreateUserRequest { private String username; private String email; }
            """);

        BackendModel model = new BackendAnalyzer(backendDir).analyze(backendDir);
        TaintTrackerImpl tracker = new TaintTrackerImpl();
        List<TaintPath> paths = tracker.trace(model);

        // Should find paths via expected repo name match (repo.repositoryInterface().contains(expectedRepoName))
        assertTrue(paths.size() > 0, "Should find taint paths when repo matches expected repo name");
    }

    @Test
    void testTaintTrackerRepositoryMatchingBySimpleServiceName(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(backendDir.resolve("com/example/service"));
        Files.createDirectories(backendDir.resolve("com/example/repository"));
        Files.createDirectories(backendDir.resolve("com/example/entity"));

        // Repository interface contains simple service name (UserService)
        write(backendDir, "com/example/controller/UserController.java", """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            @RestController @RequestMapping("/api/users")
            public class UserController {
                private final UserService userService;
                public UserController(UserService userService) { this.userService = userService; }
                @PostMapping public void create(@RequestBody CreateUserRequest req) { userService.create(req); }
            }
            """);

        write(backendDir, "com/example/service/UserService.java", """
            package com.example.service;
            import org.springframework.stereotype.Service;
            @Service
            public class UserService {
                public void create(CreateUserRequest req) { repository.save(new User(req.getUsername(), req.getEmail())); }
            }
            """);

        // Repository name contains "UserService" 
        write(backendDir, "com/example/repository/UserServiceRepository.java", """
            package com.example.repository;
            import org.springframework.data.jpa.repository.JpaRepository;
            import com.example.entity.User;
            import java.util.List;
            import java.util.Optional;
            public interface UserServiceRepository extends JpaRepository<User, Long> {
                List<User> findByUsername(String username);
                Optional<User> findById(Long id);
                User save(User user);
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

        write(backendDir, "com/example/dto/CreateUserRequest.java", """
            package com.example.dto;
            import lombok.Data;
            @Data public class CreateUserRequest { private String username; private String email; }
            """);

        BackendModel model = new BackendAnalyzer(backendDir).analyze(backendDir);
        TaintTrackerImpl tracker = new TaintTrackerImpl();
        List<TaintPath> paths = tracker.trace(model);

        // Should find paths via simple service name match (repo.repositoryInterface().contains(simpleServiceName))
        assertTrue(paths.size() > 0, "Should find taint paths when repo contains simple service name");
    }

    @Test
    void testTaintTrackerRepositoryMatchingByCalledMethods(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(backendDir.resolve("com/example/service"));
        Files.createDirectories(backendDir.resolve("com/example/repository"));
        Files.createDirectories(backendDir.resolve("com/example/entity"));

        // Service calls a method that matches repository method name
        write(backendDir, "com/example/controller/UserController.java", """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            @RestController @RequestMapping("/api/users")
            public class UserController {
                private final UserService userService;
                public UserController(UserService userService) { this.userService = userService; }
                @PostMapping public void create(@RequestBody CreateUserRequest req) { userService.create(req); }
            }
            """);

        // Service method calls findByUsernameCustom (matches repository method name)
        write(backendDir, "com/example/service/UserService.java", """
            package com.example.service;
            import org.springframework.stereotype.Service;
            @Service
            public class UserService {
                public void create(CreateUserRequest req) { 
                    repository.findByUsernameCustom(req.getUsername());
                }
            }
            """);

        // Repository has findByUsernameCustom method
        write(backendDir, "com/example/repository/UserRepository.java", """
            package com.example.repository;
            import org.springframework.data.jpa.repository.JpaRepository;
            import com.example.entity.User;
            import java.util.List;
            import java.util.Optional;
            public interface UserRepository extends JpaRepository<User, Long> {
                List<User> findByUsernameCustom(String username);
                Optional<User> findById(Long id);
                User save(User user);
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

        write(backendDir, "com/example/dto/CreateUserRequest.java", """
            package com.example.dto;
            import lombok.Data;
            @Data public class CreateUserRequest { private String username; private String email; }
            """);

        BackendModel model = new BackendAnalyzer(backendDir).analyze(backendDir);
        TaintTrackerImpl tracker = new TaintTrackerImpl();
        List<TaintPath> paths = tracker.trace(model);

        // Should find paths via called methods match (svc.calledMethods().stream().anyMatch(repo.methodName()::equals))
        assertTrue(paths.size() > 0, "Should find taint paths when service called method matches repo method");
    }
}