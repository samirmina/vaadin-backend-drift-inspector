package com.backendmcp.capability;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class DebugTest4 {

    @Test
    void testDebug(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir.resolve("com/example"));
        Files.createDirectories(vaadinDir.resolve("com/example/view"));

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

        Files.writeString(vaadinDir.resolve("com/example/view/OrderView.java"), """
            package com.example.view;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            @Route("orders")
            public class OrderView extends VerticalLayout {}
            """);

        CapabilityMapAnalyzer analyzer = new CapabilityMapAnalyzer(backendDir, vaadinDir);
        CapabilityMapReport report = analyzer.analyze(backendDir, vaadinDir);

        System.out.println("=== COMPONENTS ===");
        for (var c : report.components()) {
            System.out.println("  " + c.id() + " | " + c.type() + " | " + c.name() + " | " + c.description() + " | " + c.containerId());
        }
        System.out.println("=== RELATIONSHIPS ===");
        for (var r : report.relationships()) {
            System.out.println("  " + r.from() + " -> " + r.to() + " | " + r.label() + " | " + r.technology());
        }
    }
}
