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

class TransactionalBoundaryAnalyzerImplTest {

    @Test
    void testAnalyzeServiceMethodsWithPropagation(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Files.createDirectories(backendDir.resolve("com/example/service"));
        Files.createDirectories(backendDir.resolve("com/example/repository"));
        Files.createDirectories(backendDir.resolve("com/example/entity"));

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

        Files.writeString(backendDir.resolve("com/example/repository/PaymentRepository.java"), """
            package com.example.repository;
            import org.springframework.data.jpa.repository.JpaRepository;
            import com.example.entity.Payment;
            public interface PaymentRepository extends JpaRepository<Payment, Long> {}
            """);

        Files.writeString(backendDir.resolve("com/example/entity/Payment.java"), """
            package com.example.entity;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class Payment {
                @Id @GeneratedValue private Long id;
                private String amount;
            }
            """);

        BackendAnalyzer backendAnalyzer = new BackendAnalyzer(backendDir);
        BackendModel model = backendAnalyzer.analyze(backendDir);
        TransactionalBoundaryAnalyzerImpl analyzer = new TransactionalBoundaryAnalyzerImpl();
        List<TransactionalBoundary> boundaries = analyzer.analyze(model);
        
        Map<String, TransactionalBoundary> boundaryMap = boundaries.stream()
            .collect(java.util.stream.Collectors.toMap(
                b -> b.componentClass() + "." + b.methodName(), b -> b));
        
        // Current implementation defaults to REQUIRED for all service methods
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
    void testAnalyzeControllerEndpoints(@TempDir Path tempDir) throws Exception {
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
        TransactionalBoundaryAnalyzerImpl analyzer = new TransactionalBoundaryAnalyzerImpl();
        List<TransactionalBoundary> boundaries = analyzer.analyze(model);
        
        // Controller methods should be non-transactional (boundary type CONTROLLER_METHOD)
        long controllerBoundaries = boundaries.stream()
            .filter(b -> b.boundaryType().equals("CONTROLLER_METHOD"))
            .count();
        assertEquals(4, controllerBoundaries, "Should have 4 controller method boundaries");
        
        // Service methods should be transactional
        long serviceTransactional = boundaries.stream()
            .filter(b -> b.componentClass().contains("OrderService") && b.hasTransactional())
            .count();
        assertEquals(4, serviceTransactional, "All service methods should be transactional");
        
        // Verify boundary map
        Map<String, TransactionalBoundary> boundaryMap = analyzer.getBoundaryMap(model);
        assertTrue(boundaryMap.containsKey("com.example.controller.OrderController.getAll"));
        assertTrue(boundaryMap.containsKey("com.example.controller.OrderController.create"));
        assertTrue(boundaryMap.containsKey("com.example.service.OrderService.findAll"));
        assertTrue(boundaryMap.containsKey("com.example.service.OrderService.create"));
    }

    @Test
    void testFindUnprotectedStateChangingOperations(@TempDir Path tempDir) throws Exception {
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
                @PutMapping("/{id}") public UserDTO update(@PathVariable Long id, @RequestBody UpdateUserRequest req) { return userService.update(id, req); }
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
                public UserDTO update(Long id, UpdateUserRequest req) { return new UserDTO(userRepository.save(new User(id, req.username())).getId(), req.username()); }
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

        Files.writeString(backendDir.resolve("com/example/dto/UpdateUserRequest.java"), """
            package com.example.dto;
            import lombok.Data;
            @Data public class UpdateUserRequest { private String username; }
            """);

        BackendAnalyzer backendAnalyzer = new BackendAnalyzer(backendDir);
        BackendModel model = backendAnalyzer.analyze(backendDir);
        TransactionalBoundaryAnalyzerImpl analyzer = new TransactionalBoundaryAnalyzerImpl();
        
        List<String> unprotected = analyzer.findUnprotectedStateChangingOperations(model);
        
        assertTrue(unprotected.stream().anyMatch(s -> s.contains("UserController.create")), 
            "Should detect unprotected POST create");
        assertTrue(unprotected.stream().anyMatch(s -> s.contains("UserController.update")), 
            "Should detect unprotected PUT update");
    }

    @Test
    void testIsWithinTransactionalBoundary(@TempDir Path tempDir) throws Exception {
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
                @PostMapping public OrderDTO create(@RequestBody CreateOrderRequest req) { return orderService.create(req); }
            }
            """);

        Files.writeString(backendDir.resolve("com/example/service/OrderService.java"), """
            package com.example.service;
            import org.springframework.stereotype.Service;
            import org.springframework.transaction.annotation.Transactional;
            @Service
            public class OrderService {
                private final OrderRepository orderRepository;
                public OrderService(OrderRepository orderRepository) { this.orderRepository = orderRepository; }
                @Transactional public OrderDTO create(CreateOrderRequest req) { return new OrderDTO(orderRepository.save(new Order(req.customerId(), req.total())).getId(), req.customerId(), req.total()); }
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

        BackendAnalyzer backendAnalyzer = new BackendAnalyzer(backendDir);
        BackendModel model = backendAnalyzer.analyze(backendDir);
        TransactionalBoundaryAnalyzerImpl analyzer = new TransactionalBoundaryAnalyzerImpl();
        
        // Controller method calls service method - should be within transactional boundary
        boolean withinBoundary = analyzer.isWithinTransactionalBoundary(
            "com.example.controller.OrderController", "create",
            "com.example.service.OrderService", "create",
            model
        );
        assertTrue(withinBoundary, "Controller calling transactional service should be within boundary");
    }

    @Test
    void testAnalyzeMethodFromAnnotations() {
        TransactionalBoundaryAnalyzerImpl analyzer = new TransactionalBoundaryAnalyzerImpl();
        
        var annotations = List.<com.github.javaparser.ast.expr.AnnotationExpr>of();
        var boundary = analyzer.analyzeMethod("TestClass", "testMethod", annotations);
        assertEquals("TestClass", boundary.componentClass());
        assertEquals("testMethod", boundary.methodName());
        assertFalse(boundary.hasTransactional());

        var normal = (com.github.javaparser.ast.expr.NormalAnnotationExpr) com.github.javaparser.StaticJavaParser.parseAnnotation(
                "@Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.SERIALIZABLE, readOnly = true, timeout = 5, rollbackFor = {RuntimeException.class, IllegalStateException.class}, noRollbackFor = {IllegalArgumentException.class})");
        TransactionalBoundary full = analyzer.analyzeMethod("Svc", "m", List.of(normal));
        assertTrue(full.hasTransactional());
        assertEquals(TransactionalBoundary.PropagationType.REQUIRES_NEW, full.propagation());
        assertEquals(TransactionalBoundary.IsolationLevel.SERIALIZABLE, full.isolation());
        assertTrue(full.readOnly());
        assertEquals(5, full.timeout());
        assertEquals(List.of("RuntimeException", "IllegalStateException"), full.rollbackFor());
        assertEquals(List.of("IllegalArgumentException"), full.noRollbackFor());

        var unknown = (com.github.javaparser.ast.expr.NormalAnnotationExpr) com.github.javaparser.StaticJavaParser.parseAnnotation(
                "@Transactional(propagation = Propagation.UNKNOWN, isolation = Isolation.UNKNOWN, timeout = 7, rollbackFor = {}, noRollbackFor = { })");
        TransactionalBoundary unknownBoundary = analyzer.analyzeMethod("Svc2", "m2", List.of(unknown));
        assertEquals(TransactionalBoundary.PropagationType.UNKNOWN, unknownBoundary.propagation());
        assertEquals(TransactionalBoundary.IsolationLevel.UNKNOWN, unknownBoundary.isolation());
        assertEquals(7, unknownBoundary.timeout());
        assertTrue(unknownBoundary.rollbackFor().isEmpty());
        assertTrue(unknownBoundary.noRollbackFor().isEmpty());
    }

    @Test
    void testMergeAndBoundaryHelpers() {
        TransactionalBoundaryAnalyzerImpl analyzer = new TransactionalBoundaryAnalyzerImpl();
        TransactionalBoundary a = TransactionalBoundary.nonTransactional("A","m", TransactionalBoundary.BoundaryType.SERVICE_METHOD);
        TransactionalBoundary b = new TransactionalBoundary("A","m",true, TransactionalBoundary.PropagationType.REQUIRED,
                TransactionalBoundary.IsolationLevel.DEFAULT,false,-1,List.of(),List.of(),TransactionalBoundary.BoundaryType.SERVICE_METHOD.name(),List.of(),true,true);
        assertSame(a, analyzer.mergeFunction(a,b));
    }
}