package com.backendmcp.capability;

import com.backendmcp.backend.BackendModel;
import com.backendmcp.backend.ControllerEndpoint;
import com.backendmcp.backend.ServiceMethod;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class DebugTest3 {

    @Test
    void testDebug(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Files.createDirectories(backendDir.resolve("com/example"));

        Files.writeString(backendDir.resolve("com/example/OrderController.java"), """
            package com.example;
            import org.springframework.web.bind.annotation.*;
            @RestController @RequestMapping("/api/orders")
            public class OrderController {
                @GetMapping public String list() { return ""; }
            }
            """);

        Files.writeString(backendDir.resolve("com/example/OrderService.java"), """
            package com.example;
            import org.springframework.stereotype.Service;
            @Service
            public class OrderService {
                public String process() { return ""; }
            }
            """);

        com.backendmcp.backend.BackendAnalyzer analyzer = new com.backendmcp.backend.BackendAnalyzer(backendDir);
        BackendModel model = analyzer.analyze(backendDir);

        System.out.println("=== ENDPOINTS ===");
        for (ControllerEndpoint e : model.endpoints()) {
            System.out.println("  controllerClass: " + e.controllerClass());
        }
        System.out.println("=== SERVICE METHODS ===");
        for (ServiceMethod s : model.serviceMethods()) {
            System.out.println("  serviceClass: " + s.serviceClass());
        }
    }
}
