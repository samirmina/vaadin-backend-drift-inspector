package com.backendmcp.dataflow;

import com.backendmcp.backend.BackendAnalyzer;
import com.backendmcp.backend.BackendModel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TaintTrackerTest {

    @Test
    void testTaintTrackingFromControllerParameterToRepository(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(backendDir.resolve("com/example/service"));
        Files.createDirectories(backendDir.resolve("com/example/repository"));
        Files.createDirectories(backendDir.resolve("com/example/entity"));
        Files.createDirectories(backendDir.resolve("com/example/dto"));

        Files.writeString(backendDir.resolve("com/example/controller/UserController.java"), """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            import java.util.List;
            @RestController @RequestMapping("/api/users")
            public class UserController {
                private final UserService userService;
                public UserController(UserService userService) { this.userService = userService; }
                @GetMapping("/{id}") public UserDTO getById(@PathVariable Long id) { return userService.findById(id); }
                @PostMapping public UserDTO create(@RequestBody CreateUserRequest req) { return userService.create(req); }
            }
            """);

        Files.writeString(backendDir.resolve("com/example/service/UserService.java"), """
            package com.example.service;
            import org.springframework.stereotype.Service;
            import org.springframework.transaction.annotation.Transactional;
            @Service
            public class UserService {
                private final UserRepository userRepository;
                public UserService(UserRepository userRepository) { this.userRepository = userRepository; }
                @Transactional public UserDTO findById(Long id) { return userRepository.findById(id).orElse(null); }
                @Transactional public UserDTO create(CreateUserRequest req) { return userRepository.save(new User(req.username(), req.email())); }
            }
            """);

        Files.writeString(backendDir.resolve("com/example/repository/UserRepository.java"), """
            package com.example.repository;
            import org.springframework.data.jpa.repository.JpaRepository;
            import com.example.entity.User;
            public interface UserRepository extends JpaRepository<User, Long> {
                User findByUsername(String username);
                User findByEmail(String email);
            }
            """);

        Files.writeString(backendDir.resolve("com/example/entity/User.java"), """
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

        Files.writeString(backendDir.resolve("com/example/dto/UserDTO.java"), """
            package com.example.dto;
            import lombok.Data;
            @Data public class UserDTO { private Long id; private String username; private String email; }
            """);

        Files.writeString(backendDir.resolve("com/example/dto/CreateUserRequest.java"), """
            package com.example.dto;
            import lombok.Data;
            @Data public class CreateUserRequest { private String username; private String email; }
            """);

        BackendAnalyzer backendAnalyzer = new BackendAnalyzer(backendDir);
        BackendModel model = backendAnalyzer.analyze(backendDir);
        TaintTracker taintTracker = new TaintTrackerImpl();
        List<TaintPath> paths = taintTracker.trace(model);

        assertTrue(!paths.isEmpty(), "Should find taint paths from controller to repository");
        
        // Verify path: controller parameter -> service method -> repository method
        boolean foundControllerToService = paths.stream().anyMatch(p -> 
            p.source().origin() == TaintSource.TaintOrigin.CONTROLLER_PATH_VARIABLE
            || p.source().origin() == TaintSource.TaintOrigin.CONTROLLER_REQUEST_BODY
        );
        assertTrue(foundControllerToService, "Should track controller parameters as taint sources");
        
        boolean foundRepositorySink = paths.stream().anyMatch(p -> 
            p.sink().kind() == TaintSink.SinkKind.REPOSITORY_QUERY_PARAMETER
            || p.sink().kind() == TaintSink.SinkKind.JPA_QUERY_METHOD
        );
        assertTrue(foundRepositorySink, "Should track repository query parameters as taint sinks");
    }

    @Test
    void testTaintTrackingWithMultipleParameters(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(backendDir.resolve("com/example/service"));
        Files.createDirectories(backendDir.resolve("com/example/repository"));
        Files.createDirectories(backendDir.resolve("com/example/entity"));
        Files.createDirectories(backendDir.resolve("com/example/dto"));

        Files.writeString(backendDir.resolve("com/example/controller/OrderController.java"), """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            @RestController @RequestMapping("/api/orders")
            public class OrderController {
                private final OrderService orderService;
                public OrderController(OrderService orderService) { this.orderService = orderService; }
                @GetMapping public List<OrderDTO> findByCustomerAndStatus(
                    @RequestParam String customerId, 
                    @RequestParam String status) { 
                    return orderService.findByCustomerAndStatus(customerId, status); 
                }
            }
            """);

        Files.writeString(backendDir.resolve("com/example/service/OrderService.java"), """
            package com.example.service;
            import org.springframework.stereotype.Service;
            import java.util.List;
            @Service
            public class OrderService {
                private final OrderRepository orderRepository;
                public OrderService(OrderRepository orderRepository) { this.orderRepository = orderRepository; }
                public List<OrderDTO> findByCustomerAndStatus(String customerId, String status) { 
                    return orderRepository.findByCustomerIdAndStatus(customerId, status); 
                }
            }
            """);

        Files.writeString(backendDir.resolve("com/example/repository/OrderRepository.java"), """
            package com.example.repository;
            import org.springframework.data.jpa.repository.JpaRepository;
            import java.util.List;
            public interface OrderRepository extends JpaRepository<Order, Long> {
                List<Order> findByCustomerIdAndStatus(String customerId, String status);
            }
            """);

        Files.writeString(backendDir.resolve("com/example/entity/Order.java"), """
            package com.example.entity;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class Order {
                @Id @GeneratedValue private Long id;
                private String customerId;
                private String status;
            }
            """);

        Files.writeString(backendDir.resolve("com/example/dto/OrderDTO.java"), """
            package com.example.dto;
            import lombok.Data;
            @Data public class OrderDTO { private Long id; private String customerId; private String status; }
            """);

        BackendAnalyzer backendAnalyzer = new BackendAnalyzer(backendDir);
        BackendModel model = backendAnalyzer.analyze(backendDir);
        TaintTracker taintTracker = new TaintTrackerImpl();
        List<TaintPath> paths = taintTracker.trace(model);

        assertFalse(paths.isEmpty());
        
        // Should track both request parameters through service to repository
        long paramSources = paths.stream()
            .filter(p -> p.source().origin() == TaintSource.TaintOrigin.CONTROLLER_REQUEST_PARAM)
            .count();
        assertTrue(paramSources >= 2, "Should track both request parameters");
    }

    @Test
    void testTaintTrackingWithSpELInRepositoryQuery(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Files.createDirectories(backendDir.resolve("com/example/repository"));
        Files.createDirectories(backendDir.resolve("com/example/entity"));

        Files.writeString(backendDir.resolve("com/example/repository/SecureRepository.java"), """
            package com.example.repository;
            import org.springframework.data.jpa.repository.JpaRepository;
            import org.springframework.data.jpa.repository.Query;
            import com.example.entity.Document;
            public interface SecureRepository extends JpaRepository<Document, Long> {
                @Query("SELECT d FROM Document d WHERE d.owner = :#{principal.username}")
                Document findByOwner();
            }
            """);

        Files.writeString(backendDir.resolve("com/example/entity/Document.java"), """
            package com.example.entity;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class Document {
                @Id @GeneratedValue private Long id;
                private String owner;
                private String content;
            }
            """);

        BackendAnalyzer backendAnalyzer = new BackendAnalyzer(backendDir);
        BackendModel model = backendAnalyzer.analyze(backendDir);
        TaintTracker taintTracker = new TaintTrackerImpl();
        List<TaintPath> paths = taintTracker.trace(model);

        // Should detect SpEL expression as taint source
        boolean hasSpelSource = paths.stream().anyMatch(p -> 
            p.source().origin() == TaintSource.TaintOrigin.SPEL_EXPRESSION
        );
        assertTrue(hasSpelSource, "Should track SpEL expressions as taint sources");
    }

    @Test
    void testTaintTrackingWithNativeQuery(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Files.createDirectories(backendDir.resolve("com/example/repository"));
        Files.createDirectories(backendDir.resolve("com/example/entity"));

        Files.writeString(backendDir.resolve("com/example/repository/ReportRepository.java"), """
            package com.example.repository;
            import org.springframework.data.jpa.repository.JpaRepository;
            import org.springframework.data.jpa.repository.Query;
            import com.example.entity.Report;
            import java.util.List;
            public interface ReportRepository extends JpaRepository<Report, Long> {
                @Query(value = "SELECT * FROM reports WHERE tenant_id = ?1 AND status = ?2", nativeQuery = true)
                List<Report> findByTenantAndStatus(String tenantId, String status);
            }
            """);

        Files.writeString(backendDir.resolve("com/example/entity/Report.java"), """
            package com.example.entity;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class Report {
                @Id @GeneratedValue private Long id;
                private String tenantId;
                private String status;
            }
            """);

        BackendAnalyzer backendAnalyzer = new BackendAnalyzer(backendDir);
        BackendModel model = backendAnalyzer.analyze(backendDir);
        TaintTracker taintTracker = new TaintTrackerImpl();
        List<TaintPath> paths = taintTracker.trace(model);

        boolean hasNativeQuerySink = paths.stream().anyMatch(p -> 
            p.sink().kind() == TaintSink.SinkKind.NATIVE_QUERY
        );
        assertTrue(hasNativeQuerySink, "Should track native query parameters as taint sinks");
    }
}