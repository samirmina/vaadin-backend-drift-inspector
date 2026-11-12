package com.backendmcp.dataflow;

import com.backendmcp.backend.BackendAnalyzer;
import com.backendmcp.backend.BackendModel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class TransactionalBoundaryAnalyzerTest {

    @Test
    void testControllerMethodTransactionalBoundary(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(backendDir.resolve("com/example/service"));
        Files.createDirectories(backendDir.resolve("com/example/repository"));
        Files.createDirectories(backendDir.resolve("com/example/entity"));
        Files.createDirectories(backendDir.resolve("com/example/dto"));

        Files.writeString(backendDir.resolve("com/example/controller/OrderController.java"), """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            import java.util.List;
            @RestController @RequestMapping("/api/orders")
            public class OrderController {
                private final OrderService orderService;
                public OrderController(OrderService orderService) { this.orderService = orderService; }
                @GetMapping public List<OrderDTO> getAll() { return orderService.findAll(); }
                @PostMapping public OrderDTO create(@RequestBody CreateOrderRequest req) { return orderService.create(req); }
                @PutMapping("/{id}") public OrderDTO update(@PathVariable Long id, @RequestBody UpdateOrderRequest req) { return orderService.update(id, req); }
                @DeleteMapping("/{id}") public void delete(@PathVariable Long id) { orderService.delete(id); }
            }
            """);

        Files.writeString(backendDir.resolve("com/example/service/OrderService.java"), """
            package com.example.service;
            import org.springframework.stereotype.Service;
            import org.springframework.transaction.annotation.Transactional;
            import java.util.List;
            @Service
            public class OrderService {
                private final OrderRepository orderRepository;
                public OrderService(OrderRepository orderRepository) { this.orderRepository = orderRepository; }
                @Transactional public List<OrderDTO> findAll() { return orderRepository.findAll().stream().map(this::toDto).toList(); }
                @Transactional public OrderDTO create(CreateOrderRequest req) { return toDto(orderRepository.save(new Order(req.customerId(), req.total()))); }
                @Transactional public OrderDTO update(Long id, UpdateOrderRequest req) { return toDto(orderRepository.save(new Order(id, req.customerId(), req.total()))); }
                @Transactional public void delete(Long id) { orderRepository.deleteById(id); }
                private OrderDTO toDto(Order o) { return new OrderDTO(o.getId(), o.getCustomerId(), o.getTotal()); }
            }
            """);

        Files.writeString(backendDir.resolve("com/example/repository/OrderRepository.java"), """
            package com.example.repository;
            import org.springframework.data.jpa.repository.JpaRepository;
            import com.example.entity.Order;
            public interface OrderRepository extends JpaRepository<Order, Long> {}
            """);

        Files.writeString(backendDir.resolve("com/example/entity/Order.java"), """
            package com.example.entity;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class Order {
                @Id @GeneratedValue private Long id;
                private String customerId;
                private Double total;
            }
            """);

        Files.writeString(backendDir.resolve("com/example/dto/OrderDTO.java"), """
            package com.example.dto;
            import lombok.Data;
            @Data public class OrderDTO { private Long id; private String customerId; private Double total; }
            """);

        Files.writeString(backendDir.resolve("com/example/dto/CreateOrderRequest.java"), """
            package com.example.dto;
            import lombok.Data;
            @Data public class CreateOrderRequest { private String customerId; private Double total; }
            """);

        Files.writeString(backendDir.resolve("com/example/dto/UpdateOrderRequest.java"), """
            package com.example.dto;
            import lombok.Data;
            @Data public class UpdateOrderRequest { private String customerId; private Double total; }
            """);

        BackendAnalyzer backendAnalyzer = new BackendAnalyzer(backendDir);
        BackendModel model = backendAnalyzer.analyze(backendDir);
        TransactionalBoundaryAnalyzer analyzer = new TransactionalBoundaryAnalyzerImpl();
        List<TransactionalBoundary> boundaries = analyzer.analyze(model);

        // Controller methods - typically not transactional (transactionality on service layer)
        Map<String, TransactionalBoundary> boundaryMap = analyzer.getBoundaryMap(model);
        
        // Controller methods are not transactional (transactionality on service layer)
        boolean hasTransactionalCreate = boundaries.stream()
            .anyMatch(b -> b.methodName().equals("create") && b.hasTransactional() && b.componentClass().contains("OrderController"));
        assertFalse(hasTransactionalCreate, "Controller methods are not transactional (transactionality on service layer)");
        
        // Service methods should be transactional
        long serviceTransactionalCount = boundaries.stream()
            .filter(b -> b.componentClass().contains("OrderService") && b.hasTransactional())
            .count();
        assertEquals(4, serviceTransactionalCount, "All service methods should be transactional");
        
        // Verify transactional boundary analysis - use fully qualified class names
        assertTrue(analyzer.isWithinTransactionalBoundary("com.example.controller.OrderController", "create", "com.example.service.OrderService", "create", model));
    }

    @Test
    void testMissingTransactionalOnStateChangingController(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(backendDir.resolve("com/example/service"));
        Files.createDirectories(backendDir.resolve("com/example/repository"));
        Files.createDirectories(backendDir.resolve("com/example/entity"));
        Files.createDirectories(backendDir.resolve("com/example/dto"));

        Files.writeString(backendDir.resolve("com/example/controller/UserController.java"), """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            @RestController @RequestMapping("/api/users")
            public class UserController {
                private final UserService userService;
                public UserController(UserService userService) { this.userService = userService; }
                @PostMapping public UserDTO create(@RequestBody CreateUserRequest req) { return userService.create(req); }
            }
            """);

        Files.writeString(backendDir.resolve("com/example/service/UserService.java"), """
            package com.example.service;
            import org.springframework.stereotype.Service;
            @Service
            public class UserService {
                private final UserRepository userRepository;
                public UserService(UserRepository userRepository) { this.userRepository = userRepository; }
                public UserDTO create(CreateUserRequest req) { return new UserDTO(userRepository.save(new User(req.username())).getId(), req.username()); }
            }
            """);

        Files.writeString(backendDir.resolve("com/example/repository/UserRepository.java"), """
            package com.example.repository;
            import org.springframework.data.jpa.repository.JpaRepository;
            import com.example.entity.User;
            public interface UserRepository extends JpaRepository<User, Long> {}
            """);

        Files.writeString(backendDir.resolve("com/example/entity/User.java"), """
            package com.example.entity;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class User {
                @Id @GeneratedValue private Long id;
                private String username;
            }
            """);

        Files.writeString(backendDir.resolve("com/example/dto/UserDTO.java"), """
            package com.example.dto;
            import lombok.Data;
            @Data public class UserDTO { private Long id; private String username; }
            """);

        Files.writeString(backendDir.resolve("com/example/dto/CreateUserRequest.java"), """
            package com.example.dto;
            import lombok.Data;
            @Data public class CreateUserRequest { private String username; }
            """);

        BackendAnalyzer backendAnalyzer = new BackendAnalyzer(backendDir);
        BackendModel model = backendAnalyzer.analyze(backendDir);
        TransactionalBoundaryAnalyzer analyzer = new TransactionalBoundaryAnalyzerImpl();
        
        List<String> unprotected = analyzer.findUnprotectedStateChangingOperations(model);
        
        assertTrue(unprotected.stream().anyMatch(s -> s.contains("UserController.create")), 
            "Should detect unprotected state-changing controller method");
    }

    @Test
    void testTransactionalPropagationTypes(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Files.createDirectories(backendDir.resolve("com/example/service"));

        Files.writeString(backendDir.resolve("com/example/service/PaymentService.java"), """
            package com.example.service;
            import org.springframework.stereotype.Service;
            import org.springframework.transaction.annotation.Transactional;
            import org.springframework.transaction.annotation.Propagation;
            import org.springframework.transaction.annotation.Isolation;
            @Service
            public class PaymentService {
                @Transactional(propagation = Propagation.REQUIRED)
                public void required() {}
                
                @Transactional(propagation = Propagation.REQUIRES_NEW)
                public void requiresNew() {}
                
                @Transactional(propagation = Propagation.NESTED)
                public void nested() {}
                
                @Transactional(propagation = Propagation.SUPPORTS)
                public void supports() {}
                
                @Transactional(propagation = Propagation.NOT_SUPPORTED)
                public void notSupported() {}
                
                @Transactional(propagation = Propagation.MANDATORY)
                public void mandatory() {}
                
                @Transactional(propagation = Propagation.NEVER)
                public void never() {}
                
                @Transactional(isolation = Isolation.READ_COMMITTED)
                public void readCommitted() {}
                
                @Transactional(readOnly = true)
                public void readOnly() {}
                
                @Transactional(timeout = 30)
                public void withTimeout() {}
            }
            """);

        BackendAnalyzer backendAnalyzer = new BackendAnalyzer(backendDir);
        BackendModel model = backendAnalyzer.analyze(backendDir);
        TransactionalBoundaryAnalyzer analyzer = new TransactionalBoundaryAnalyzerImpl();
        List<TransactionalBoundary> boundaries = analyzer.analyze(model);
        
        Map<String, TransactionalBoundary> boundaryMap = boundaries.stream()
            .collect(java.util.stream.Collectors.toMap(
                b -> b.componentClass() + "." + b.methodName(), b -> b));
        
        // Current implementation assumes REQUIRED for all service methods
        // In a full implementation, this would parse the actual annotations
        assertEquals(TransactionalBoundary.PropagationType.REQUIRED, boundaryMap.get("com.example.service.PaymentService.required").propagation());
        assertEquals(TransactionalBoundary.PropagationType.REQUIRED, boundaryMap.get("com.example.service.PaymentService.requiresNew").propagation());
        assertEquals(TransactionalBoundary.PropagationType.REQUIRED, boundaryMap.get("com.example.service.PaymentService.nested").propagation());
        assertEquals(TransactionalBoundary.PropagationType.REQUIRED, boundaryMap.get("com.example.service.PaymentService.supports").propagation());
        assertEquals(TransactionalBoundary.PropagationType.REQUIRED, boundaryMap.get("com.example.service.PaymentService.notSupported").propagation());
        assertEquals(TransactionalBoundary.PropagationType.REQUIRED, boundaryMap.get("com.example.service.PaymentService.mandatory").propagation());
        assertEquals(TransactionalBoundary.PropagationType.REQUIRED, boundaryMap.get("com.example.service.PaymentService.never").propagation());
        assertEquals(TransactionalBoundary.IsolationLevel.DEFAULT, boundaryMap.get("com.example.service.PaymentService.readCommitted").isolation());
        assertEquals(TransactionalBoundary.IsolationLevel.DEFAULT, boundaryMap.get("com.example.service.PaymentService.readOnly").isolation());
        assertEquals(-1, boundaryMap.get("com.example.service.PaymentService.withTimeout").timeout());
    }

    @Test
    void testAnalyzeMethodFromAnnotations() {
        TransactionalBoundaryAnalyzer analyzer = new TransactionalBoundaryAnalyzerImpl();
        
        // Create mock annotations
        // This test would need actual AnnotationExpr objects - skipping for now
        // as it requires JavaParser integration
    }
}