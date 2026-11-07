package com.backendmcp.dataflow;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class DataFlowSmokeTest {

    @Test
    void testDataFlowTraceGeneration(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(backendDir.resolve("com/example/service"));
        Files.createDirectories(backendDir.resolve("com/example/entity"));
        Files.createDirectories(vaadinDir.resolve("com/example/view"));

        Files.writeString(backendDir.resolve("com/example/controller/UserController.java"), """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            import java.util.List;
            @RestController @RequestMapping("/api/users")
            public class UserController {
                private final UserService userService;
                public UserController(UserService userService) { this.userService = userService; }
                @GetMapping public List<UserDTO> getAll() { return userService.findAll(); }
                @PostMapping public UserDTO create(@RequestBody CreateUserRequest req) { return userService.create(req); }
                @PutMapping("/{id}") public UserDTO update(@PathVariable Long id, @RequestBody UpdateUserRequest req) { return userService.update(id, req); }
                @DeleteMapping("/{id}") public void delete(@PathVariable Long id) { userService.delete(id); }
            }
            """);

        Files.writeString(backendDir.resolve("com/example/service/UserService.java"), """
            package com.example.service;
            import org.springframework.stereotype.Service;
            import java.util.List;
            @Service
            public class UserService {
                public List<UserDTO> findAll() { return List.of(); }
                public UserDTO create(CreateUserRequest req) { return null; }
                public UserDTO update(Long id, UpdateUserRequest req) { return null; }
                public void delete(Long id) {}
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

        Files.writeString(vaadinDir.resolve("com/example/view/UserListView.java"), """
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

        System.out.println("Traces: " + report.getTotalTraces());
        for (var t : report.getTraces()) {
            System.out.println("  Trace: " + t.getHttpMethod() + " " + t.getEndpointPath() + " entities=" + t.getEntities());
        }
        System.out.println("Issues: " + report.getTotalIssues());
        for (var i : report.getIssues()) {
            System.out.println("  Issue: " + i.getType() + " " + i.getSeverity() + " " + i.getDescription());
        }

        assertEquals(4, report.getTotalTraces());
        assertTrue(report.getTotalIssues() > 0);
    }

    @Test
    void testNPlusOneDetection(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(backendDir.resolve("com/example/service"));
        Files.createDirectories(backendDir.resolve("com/example/entity"));
        Files.createDirectories(vaadinDir);

        Files.writeString(backendDir.resolve("com/example/controller/OrderController.java"), """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            import java.util.List;
            @RestController @RequestMapping("/api/orders")
            public class OrderController {
                private final OrderService orderService;
                public OrderController(OrderService orderService) { this.orderService = orderService; }
                @GetMapping public List<OrderDTO> getAll() { return orderService.findAllWithItems(); }
            }
            """);

        Files.writeString(backendDir.resolve("com/example/service/OrderService.java"), """
            package com.example.service;
            import org.springframework.stereotype.Service;
            import java.util.List;
            @Service
            public class OrderService {
                public List<OrderDTO> findAllWithItems() { return List.of(); }
            }
            """);

        Files.writeString(backendDir.resolve("com/example/entity/Order.java"), """
            package com.example.entity;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class Order {
                @Id @GeneratedValue private Long id;
                private String orderNumber;
                @OneToMany private List<OrderItem> items;
            }
            """);

        Files.writeString(backendDir.resolve("com/example/entity/OrderItem.java"), """
            package com.example.entity;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class OrderItem {
                @Id @GeneratedValue private Long id;
                private String productName;
                private Integer quantity;
            }
            """);

        DataFlowAnalyzer analyzer = new DataFlowAnalyzer(backendDir, vaadinDir);
        DataFlowReport report = analyzer.analyze(backendDir, vaadinDir);

        System.out.println("=== N+1 Test ===");
        System.out.println("Traces: " + report.getTotalTraces());
        for (var t : report.getTraces()) {
            System.out.println("  Trace: " + t.getHttpMethod() + " " + t.getEndpointPath() + " entities=" + t.getEntities());
        }
        System.out.println("Issues: " + report.getTotalIssues());
        for (var i : report.getIssues()) {
            System.out.println("  Issue: " + i.getType() + " " + i.getSeverity() + " " + i.getDescription());
        }

        long nPlusOneIssues = report.getIssues().stream()
            .filter(i -> i.getType() == DataFlowIssueType.N_PLUS_ONE)
            .count();
        assertTrue(nPlusOneIssues > 0, "Should detect N+1 query risk");
    }

    @Test
    void testMissingTransactionalDetection(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(backendDir.resolve("com/example/service"));
        Files.createDirectories(vaadinDir);

        Files.writeString(backendDir.resolve("com/example/controller/UserController.java"), """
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

        Files.writeString(backendDir.resolve("com/example/service/UserService.java"), """
            package com.example.service;
            import org.springframework.stereotype.Service;
            @Service
            public class UserService {
                public UserDTO create(CreateUserRequest req) { return null; }
                public UserDTO update(Long id, UpdateUserRequest req) { return null; }
                public void delete(Long id) {}
            }
            """);

        DataFlowAnalyzer analyzer = new DataFlowAnalyzer(backendDir, vaadinDir);
        DataFlowReport report = analyzer.analyze(backendDir, vaadinDir);

        System.out.println("=== Transactional Test ===");
        System.out.println("Issues: " + report.getTotalIssues());
        for (var i : report.getIssues()) {
            System.out.println("  Issue: " + i.getType() + " " + i.getSeverity() + " " + i.getDescription());
        }

        long transactionalIssues = report.getIssues().stream()
            .filter(i -> i.getType() == DataFlowIssueType.MISSING_TRANSACTIONAL)
            .count();
        assertTrue(transactionalIssues > 0, "Should detect missing @Transactional on state-changing endpoints");
    }

    @Test
    void testLazyLoadingDetection(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir.resolve("com/example/controller"));
        Files.createDirectories(backendDir.resolve("com/example/entity"));
        Files.createDirectories(vaadinDir.resolve("com/example/view"));

        Files.writeString(backendDir.resolve("com/example/controller/UserController.java"), """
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

        Files.writeString(backendDir.resolve("com/example/entity/User.java"), """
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

        Files.writeString(vaadinDir.resolve("com/example/view/UserListView.java"), """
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

        System.out.println("=== Lazy Loading Test ===");
        System.out.println("Issues: " + report.getTotalIssues());
        for (var i : report.getIssues()) {
            System.out.println("  Issue: " + i.getType() + " " + i.getSeverity() + " " + i.getDescription());
        }

        long lazyLoadingIssues = report.getIssues().stream()
            .filter(i -> i.getType() == DataFlowIssueType.LAZY_LOADING)
            .count();
        assertTrue(lazyLoadingIssues > 0, "Should detect lazy loading risk in Vaadin view");
    }

    @Test
    void testReportSummaries(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);

        Files.writeString(backendDir.resolve("User.java"), "package test; @Entity public class User { @Id Long id; }");

        DataFlowAnalyzer analyzer = new DataFlowAnalyzer(backendDir, vaadinDir);
        DataFlowReport report = analyzer.analyze(backendDir, vaadinDir);

        assertNotNull(report.getTraces());
        assertNotNull(report.getIssues());
        assertTrue(report.getIssuesByType().size() >= 0);
        assertTrue(report.getIssuesBySeverity().size() >= 0);
    }
}
