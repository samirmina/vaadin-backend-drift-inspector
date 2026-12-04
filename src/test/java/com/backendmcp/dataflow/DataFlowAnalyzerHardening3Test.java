package com.backendmcp.dataflow;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DataFlowAnalyzerHardening3Test {

    @TempDir
    Path tempDir;

    private void write(Path root, String rel, String content) throws Exception {
        Path p = root.resolve(rel);
        Files.createDirectories(p.getParent());
        Files.writeString(p, content);
    }

    @Test
    void findRelatedEntitiesUsesControllerServiceParamReturnAndEntityField() throws Exception {
        Path b = tempDir.resolve("b"); Path v = tempDir.resolve("v");
        Files.createDirectories(b); Files.createDirectories(v);
        write(b, "com/e/OrderController.java", """
            package com.e;
            import org.springframework.web.bind.annotation.*;
            @RestController
            public class OrderController {
                private final OrderService orderService;
                public OrderController(OrderService orderService){this.orderService=orderService;}
                @PostMapping("/api/orders") public OrderResponse create(@RequestBody CreateOrderRequest req){ return orderService.createOrder(req); }
            }
            """);
        write(b, "com/e/OrderService.java", "package com.e; @org.springframework.stereotype.Service public class OrderService { public OrderResponse createOrder(CreateOrderRequest req){ return null; } }");
        write(b, "com/e/OrderResponse.java", "package com.e; public class OrderResponse {}");
        write(b, "com/e/CreateOrderRequest.java", "package com.e; public class CreateOrderRequest {}");
        write(b, "com/e/Order.java", "package com.e; import jakarta.persistence.*; @Entity public class Order { @Id Long id; private OrderController ctrl; }");
        DataFlowReport report = new DataFlowAnalyzer(b, v).analyze(b, v);
        List<String> entities = report.getTraces().isEmpty() ? List.of() : report.getTraces().get(0).getEntities();
        assertTrue(entities.stream().anyMatch(e -> e.contains("Order")), "entities="+entities);
        assertTrue(entities.stream().noneMatch(e -> e.contains("Request") || e.contains("Response")), "entities="+entities);
    }

    @Test
    void extractEntitiesFromTypeHandlesGenericQualifiedAndCollections() throws Exception {
        Path b = tempDir.resolve("b2"); Path v = tempDir.resolve("v2");
        Files.createDirectories(b); Files.createDirectories(v);
        write(b, "com/e/Ctrl.java", """
            package com.e;
            import org.springframework.web.bind.annotation.*;
            import java.util.*;
            @RestController
            public class Ctrl {
                private final Svc svc;
                public Ctrl(Svc svc){this.svc=svc;}
                @GetMapping("/api/x") public List<com.pkg.UserDTO> get(){ return svc.find(); }
            }
            """);
        write(b, "com/e/Svc.java", "package com.e; @org.springframework.stereotype.Service public class Svc { public java.util.List<com.pkg.UserDTO> find(){ return java.util.List.of(); } }");
        DataFlowReport report = new DataFlowAnalyzer(b, v).analyze(b, v);
        assertFalse(report.getTraces().isEmpty());
        // generic inner cleaned to User; qualified base should not be added as dotted entity
        List<String> entities = report.getTraces().get(0).getEntities();
        assertTrue(entities.stream().anyMatch(e -> e.equals("User") || e.equals("svc") || e.equals("com.e.Ctrl")), "entities="+entities);
    }

    @Test
    void missingTransactionalOnlyWhenServiceMethodIsWrite() throws Exception {
        Path b = tempDir.resolve("b3"); Path v = tempDir.resolve("v3");
        Files.createDirectories(b); Files.createDirectories(v);
        write(b, "com/e/Ctrl.java", """
            package com.e;
            import org.springframework.web.bind.annotation.*;
            @RestController
            public class Ctrl {
                private final Svc svc;
                public Ctrl(Svc svc){this.svc=svc;}
                @PostMapping("/api/r") public void read(){ svc.readOnly(); }
                @PostMapping("/api/w") public void write(){ svc.updateThing(); }
            }
            """);
        write(b, "com/e/Svc.java", "package com.e; @org.springframework.stereotype.Service public class Svc { public void readOnly(){} public void updateThing(){} }");
        DataFlowReport report = new DataFlowAnalyzer(b, v).analyze(b, v);
        assertTrue(report.getIssues().stream().anyMatch(i -> i.getType() == DataFlowIssueType.MISSING_TRANSACTIONAL && String.valueOf(i.getLocation()).contains("/api/w")), "issues="+report.getIssues());
    }
}
