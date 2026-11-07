package com.backendmcp.drift;

import com.backendmcp.config.DriftInspectorConfig;
import com.backendmcp.model.DriftReport;
import com.backendmcp.vaadin.NavigationAnalyzer;
import com.backendmcp.vaadin.NavigationReport;
import com.backendmcp.vaadin.PageNavigationInfo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class EdgeCaseSmokeTest {

    @Test
    void testMissingBackendPath(@TempDir Path tempDir) throws IOException {
        Path vaadinDir = tempDir.resolve("vaadin");
        Path backendDir = tempDir.resolve("backend");
        
        vaadinDir.toFile().mkdirs();
        Files.writeString(vaadinDir.resolve("View.java"), "package test; @com.vaadin.flow.router.Route(\"test\") public class View {}");
        
        DriftDetector detector = new DriftDetector(DriftInspectorConfig.defaults());
        
        assertThrows(RuntimeException.class, () -> {
            detector.detect(tempDir.resolve("nonexistent"), vaadinDir);
        });
    }

    @Test
    void testMissingVaadinPath(@TempDir Path tempDir) throws IOException {
        Path backendDir = tempDir.resolve("backend");
        Files.createDirectories(backendDir);
        
        String backendCode = "package com.example; @jakarta.persistence.Entity class User { @jakarta.persistence.Id @jakarta.persistence.GeneratedValue Long id; }";
        Files.writeString(tempDir.resolve("backend/User.java"), backendCode);
        
        Path vaadinDir = tempDir.resolve("vaadin");
        
        assertThrows(RuntimeException.class, () -> {
            new com.backendmcp.drift.DriftDetector(com.backendmcp.config.DriftInspectorConfig.defaults())
                .detect(backendDir, tempDir.resolve("nonexistent"));
        });
    }

    @Test
    void testMalformedConfig(@TempDir Path tempDir) throws IOException {
        Path configFile = tempDir.resolve("bad-config.yaml");
        Files.writeString(configFile, "invalid: yaml: content: [");
        
        com.backendmcp.config.DriftInspectorConfig config = com.backendmcp.config.ConfigLoader.load(configFile.getParent());
        assertNotNull(config);
        assertTrue(config.exclude().paths().size() > 0);
    }

    @Test
    void testEmptyDirectories(@TempDir Path tempDir) throws IOException {
        Path backendDir = tempDir.resolve("backend");
        Path vaadinDir = tempDir.resolve("vaadin");
        backendDir.toFile().mkdirs();
        vaadinDir.toFile().mkdirs();
        
        com.backendmcp.drift.DriftDetector detector = new com.backendmcp.drift.DriftDetector(com.backendmcp.config.DriftInspectorConfig.defaults());
        com.backendmcp.model.DriftReport report = detector.detect(backendDir, vaadinDir);
        
        assertNotNull(report);
        assertEquals(0, report.orphanedVaadinBindings().size());
        assertEquals(0, report.missingUiForBackendFeatures().size());
        assertEquals(0, report.structuralIssues().size());
    }

    @Test
    void testNonJavaFilesIgnored(@TempDir Path tempDir) throws IOException {
        Path vaadinDir = tempDir.resolve("vaadin");
        vaadinDir.toFile().mkdirs();
        
        Files.writeString(vaadinDir.resolve("View.java"), "package test; @com.vaadin.flow.router.Route(\"test\") public class View {}");
        Files.writeString(vaadinDir.resolve("style.css"), "body { color: red; }");
        Files.writeString(vaadinDir.resolve("script.js"), "console.log('hello');");
        Files.writeString(vaadinDir.resolve("README.md"), "# Test");
        
        NavigationAnalyzer analyzer = new NavigationAnalyzer();
        NavigationReport report = analyzer.analyze(tempDir.resolve("vaadin"));
        
        assertEquals(1, report.getTotalPages());
    }

    @Test
    void testNestedPackages(@TempDir Path tempDir) throws IOException {
        String javaCode = """
            package com.example.features.user.profile;
            
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.orderedlayout.VerticalLayout;
            
            @Route("user/profile")
            public class ProfileView extends com.vaadin.flow.component.orderedlayout.VerticalLayout {}
            """;
        
        Path viewFile = tempDir.resolve("vaadin/com/example/features/user/profile/ProfileView.java");
        Files.createDirectories(viewFile.getParent());
        Files.writeString(viewFile, javaCode);
        
        NavigationAnalyzer analyzer = new NavigationAnalyzer();
        NavigationReport report = analyzer.analyze(tempDir.resolve("vaadin"));
        
        assertEquals(1, report.getTotalPages());
        assertEquals("/user/profile", report.getPages().get(0).getRoutePath());
    }

    @Test
    void testMalformedJavaFiles(@TempDir Path tempDir) throws IOException {
        Files.writeString(tempDir.resolve("BadCode.java"), "public class BadCode { invalid syntax }");
        
        NavigationAnalyzer analyzer = new NavigationAnalyzer();
        NavigationReport report = analyzer.analyze(tempDir);
        
        assertEquals(0, report.getTotalPages());
    }

    @Test
    void testSymlinksIgnored(@TempDir Path tempDir) throws IOException {
        Path vaadinDir = tempDir.resolve("vaadin");
        vaadinDir.toFile().mkdirs();
        
        Path realFile = vaadinDir.resolve("RealView.java");
        Files.writeString(realFile, "package test; @com.vaadin.flow.router.Route(\"real\") public class RealView {}");
        
        try {
            Path linkFile = vaadinDir.resolve("LinkView.java");
            Files.createSymbolicLink(linkFile, realFile);
        } catch (Exception e) {
            // Symlinks not supported, skip
        }
        
        NavigationAnalyzer analyzer = new NavigationAnalyzer();
        NavigationReport report = analyzer.analyze(vaadinDir);
        
        assertTrue(report.getTotalPages() >= 1);
    }

    @Test
    void testLargeFileHandling(@TempDir Path tempDir) throws IOException {
        StringBuilder largeCode = new StringBuilder("package test;\n");
        largeCode.append("import com.vaadin.flow.router.Route;\n");
        largeCode.append("import com.vaadin.flow.component.orderedlayout.VerticalLayout;\n");
        largeCode.append("@Route(\"large\")\n");
        largeCode.append("public class LargeView extends VerticalLayout {\n");
        
        for (int i = 0; i < 1000; i++) {
            largeCode.append("    private com.vaadin.flow.component.button.Button button").append(i).append(" = new com.vaadin.flow.component.button.Button(\"Btn").append(i).append("\");\n");
        }
        largeCode.append("}\n");
        
        Path largeFile = tempDir.resolve("LargeView.java");
        Files.writeString(largeFile, largeCode.toString());
        
        NavigationAnalyzer analyzer = new NavigationAnalyzer();
        NavigationReport report = analyzer.analyze(tempDir);
        
        assertEquals(1, report.getTotalPages());
        assertTrue(report.getTotalInteractiveElements() >= 1000);
    }
}
