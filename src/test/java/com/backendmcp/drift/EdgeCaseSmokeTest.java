package com.backendmcp.drift;

import com.backendmcp.config.DriftInspectorConfig;
import com.backendmcp.drift.DriftDetector;
import com.backendmcp.model.DriftReport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

import static org.junit.jupiter.api.Assertions.*;

class EdgeCaseSmokeTest {

    @Test
    void testEmptyBackend(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);
        
        DriftDetector detector = new DriftDetector(DriftInspectorConfig.defaults());
        DriftReport report = detector.detect(tempDir.resolve("backend"), tempDir.resolve("vaadin"));
        
        assertEquals(0, report.orphanedVaadinBindings().size());
        assertEquals(0, report.missingUiForBackendFeatures().size());
    }

    @Test
    void testSymlinksIgnored(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);

        Files.writeString(backendDir.resolve("User.java"), "package test; @Entity public class User { @Id Long id; }");
        
        Path symlink = vaadinDir.resolve("UserView.java");
        Files.createSymbolicLink(symlink, tempDir.resolve("backend/User.java").toAbsolutePath());
        
        com.backendmcp.drift.DriftDetector detector = new com.backendmcp.drift.DriftDetector(com.backendmcp.config.DriftInspectorConfig.defaults());
        com.backendmcp.model.DriftReport report = detector.detect(tempDir.resolve("backend"), tempDir.resolve("vaadin"));
        
        assertEquals(0, report.orphanedVaadinBindings().size());
    }

    @Test
    void testNonJavaFilesIgnored(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir);
        Files.createDirectories(vaadinDir);

        Files.writeString(backendDir.resolve("User.java"), "package test; @Entity public class User { @Id Long id; }");
        Files.writeString(vaadinDir.resolve("View.tsx"), "const View = () => <div>Test</div>;");
        Files.writeString(vaadinDir.resolve("styles.css"), ".test { color: red; }");
        Files.writeString(vaadinDir.resolve("README.md"), "# Test");
        
        com.backendmcp.drift.DriftDetector detector = new com.backendmcp.drift.DriftDetector(com.backendmcp.config.DriftInspectorConfig.defaults());
        com.backendmcp.model.DriftReport report = detector.detect(tempDir.resolve("backend"), tempDir.resolve("vaadin"));
        
        assertEquals(0, report.orphanedVaadinBindings().size());
    }

    @Test
    void testNestedPackages(@TempDir Path tempDir) throws Exception {
        String backendCode = """
            package com.example.deep.nested.controller;
            import org.springframework.web.bind.annotation.*;
            @RestController @RequestMapping("/api/deep")
            public class DeepController {
                @GetMapping public String deep() { return "deep"; }
            }
            """;
        
        String vaadinCode = """
            package com.example.deep.nested.view;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            @Route("deep/nested")
            public class DeepView extends VerticalLayout {}
            """;
        
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        Files.createDirectories(backendDir.resolve("com/example/deep/nested/controller"));
        Files.createDirectories(vaadinDir.resolve("com/example/deep/nested/view"));
        Files.writeString(backendDir.resolve("com/example/deep/nested/controller/DeepController.java"), backendCode);
        Files.writeString(vaadinDir.resolve("com/example/deep/nested/view/DeepView.java"), vaadinCode);
        
        com.backendmcp.drift.DriftDetector detector = new com.backendmcp.drift.DriftDetector(com.backendmcp.config.DriftInspectorConfig.defaults());
        com.backendmcp.model.DriftReport report = detector.detect(tempDir.resolve("backend"), tempDir.resolve("vaadin"));
        
        assertEquals(1, report.missingUiForBackendFeatures().size());
        assertEquals("GET /api/deep", report.missingUiForBackendFeatures().get(0).getEndpoint());
    }
}