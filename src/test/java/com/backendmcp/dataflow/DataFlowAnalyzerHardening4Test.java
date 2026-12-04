package com.backendmcp.dataflow;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DataFlowAnalyzerHardening4Test {

    @TempDir
    Path tempDir;

    private void write(Path root, String rel, String content) throws Exception {
        Path p = root.resolve(rel);
        Files.createDirectories(p.getParent());
        Files.writeString(p, content);
    }

    @Test
    void findRelatedEntitiesMatchesServiceMethodHeuristics() throws Exception {
        Path b = tempDir.resolve("b"); Path v = tempDir.resolve("v");
        Files.createDirectories(b); Files.createDirectories(v);
        write(b, "com/e/InvoiceController.java", """
            package com.e;
            import org.springframework.web.bind.annotation.*;
            @RestController
            public class InvoiceController {
                private final InvoiceService invoiceService;
                public InvoiceController(InvoiceService invoiceService){this.invoiceService=invoiceService;}
                @GetMapping("/api/invoices") public InvoiceDTO get(){ return invoiceService.findInvoice(); }
            }
            """);
        write(b, "com/e/InvoiceService.java", """
            package com.e;
            import org.springframework.stereotype.Service;
            @Service
            public class InvoiceService { public InvoiceDTO findInvoice(){ return null; } public void unrelated(){ } }
            """);
        write(b, "com/e/InvoiceDTO.java", "package com.e; public class InvoiceDTO {}");
        DataFlowReport report = new DataFlowAnalyzer(b, v).analyze(b, v);
        List<String> entities = report.getTraces().isEmpty() ? List.of() : report.getTraces().get(0).getEntities();
        assertTrue(entities.stream().anyMatch(e -> e.toLowerCase().contains("invoice")), "entities="+entities);
    }

    @Test
    void findRelatedEntitiesDoesNotMatchUnrelatedService() throws Exception {
        Path b = tempDir.resolve("b2"); Path v = tempDir.resolve("v2");
        Files.createDirectories(b); Files.createDirectories(v);
        write(b, "com/e/UserController.java", """
            package com.e;
            import org.springframework.web.bind.annotation.*;
            @RestController
            public class UserController {
                private final UserService userService;
                public UserController(UserService userService){this.userService=userService;}
                @GetMapping("/api/users") public String get(){ return userService.getName(); }
            }
            """);
        write(b, "com/e/UserService.java", "package com.e; @org.springframework.stereotype.Service public class UserService { public String getName(){ return \"\"; } }");
        write(b, "com/e/PaymentService.java", "package com.e; @org.springframework.stereotype.Service public class PaymentService { public void savePayment(){} }");
        DataFlowReport report = new DataFlowAnalyzer(b, v).analyze(b, v);
        assertFalse(report.getTraces().isEmpty());
        List<String> entities = report.getTraces().get(0).getEntities();
        assertTrue(entities.stream().noneMatch(e -> e.equalsIgnoreCase("Payment")), "entities="+entities);
    }

    @Test
    void extractEntitiesFromTypeNormalizesDtoRequestResponse() throws Exception {
        Path b = tempDir.resolve("b3"); Path v = tempDir.resolve("v3");
        Files.createDirectories(b); Files.createDirectories(v);
        write(b, "com/e/Ctrl.java", """
            package com.e;
            import org.springframework.web.bind.annotation.*;
            @RestController
            public class Ctrl {
                private final Svc svc;
                public Ctrl(Svc svc){this.svc=svc;}
                @PostMapping("/api/x") public UserResponseDTO create(@RequestBody CreateUserRequest req){ return svc.create(req); }
            }
            """);
        write(b, "com/e/Svc.java", "package com.e; @org.springframework.stereotype.Service public class Svc { public UserResponseDTO create(CreateUserRequest req){ return null; } }");
        write(b, "com/e/UserResponseDTO.java", "package com.e; public class UserResponseDTO {}");
        write(b, "com/e/CreateUserRequest.java", "package com.e; public class CreateUserRequest {}");
        DataFlowReport report = new DataFlowAnalyzer(b, v).analyze(b, v);
        List<String> entities = report.getTraces().isEmpty() ? List.of() : report.getTraces().get(0).getEntities();
        assertTrue(entities.stream().noneMatch(e -> e.contains("DTO") || e.contains("Request") || e.contains("Response")), "entities="+entities);
        assertTrue(entities.stream().noneMatch(e -> e.contains("DTO") || e.contains("Request") || e.contains("Response")), "entities="+entities);
    }
}
