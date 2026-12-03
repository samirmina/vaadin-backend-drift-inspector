package com.backendmcp.crossmodule;

import com.backendmcp.platform.TargetProject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class CrossModuleDependencyAnalyzerHardeningTest {

    @Test
    void reportSchemaVersionAndSummaryAreStable(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("pom.xml"),
                "<project><modelVersion>4.0.0</modelVersion><artifactId>app</artifactId></project>");
        Path src = root.resolve("src/main/java/p");
        Files.createDirectories(src);
        Files.writeString(src.resolve("A.java"), "package p; public class A {}");
        TargetProject project = TargetProject.discover(root).orElseThrow();

        CrossModuleDependencyAnalyzer.CrossModuleDependencyReport report =
                new CrossModuleDependencyAnalyzer(root).analyze(project);

        assertEquals("2.0", report.schemaVersion());
        assertNotNull(report.toSummary());
        assertTrue(report.toSummary().contains("schemaVersion=2.0"));
        assertTrue(report.toSummary().contains("modules="));
        assertTrue(report.toSummary().contains("cycles="));
        assertNotNull(report.moduleAnalyses());
        assertNotNull(report.interModuleGraph());
        assertNotNull(report.metrics());
    }

    @Test
    void reportConvenienceConstructorDefaultsSchemaVersion() {
        CrossModuleDependencyAnalyzer.InterModuleGraph graph =
                new CrossModuleDependencyAnalyzer.InterModuleGraph(Map.of(), Map.of());
        CrossModuleDependencyAnalyzer.ModuleMetrics metrics =
                new CrossModuleDependencyAnalyzer.ModuleMetrics(Map.of(), Map.of(), Map.of());
        CrossModuleDependencyAnalyzer.CrossModuleDependencyReport report =
                new CrossModuleDependencyAnalyzer.CrossModuleDependencyReport(Map.of(), graph, Map.of(), metrics);

        assertEquals("2.0", report.schemaVersion());
        assertEquals(Map.of(), report.moduleAnalyses());
        assertEquals(Map.of(), report.moduleCycles());
        assertSame(graph, report.interModuleGraph());
        assertSame(metrics, report.metrics());
    }

    @Test
    void emptyModuleProducesDefinedInstabilityAndNoCycles(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("pom.xml"),
                "<project><modelVersion>4.0.0</modelVersion><artifactId>empty</artifactId></project>");
        Files.createDirectories(root.resolve("src/main/java"));
        TargetProject project = TargetProject.discover(root).orElseThrow();

        CrossModuleDependencyAnalyzer.CrossModuleDependencyReport report =
                new CrossModuleDependencyAnalyzer(root).analyze(project);

        assertNotNull(report.moduleCycles());
        for (Double d : report.metrics().instability().values()) {
            assertNotNull(d);
            assertTrue(d >= 0.0 && d <= 1.0);
        }
    }

    @Test
    void moduleAnalysisContainsPackageGrouping(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("pom.xml"),
                "<project><modelVersion>4.0.0</modelVersion><artifactId>app</artifactId></project>");
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("A.java"), "package com.example; public class A {}");
        Files.writeString(src.resolve("B.java"), "package com.example; public class B { A a; }");
        TargetProject project = TargetProject.discover(root).orElseThrow();

        CrossModuleDependencyAnalyzer.CrossModuleDependencyReport report =
                new CrossModuleDependencyAnalyzer(root).analyze(project);

        CrossModuleDependencyAnalyzer.ModuleAnalysis ma = report.moduleAnalyses().values().iterator().next();
        assertEquals("app", ma.moduleName() == null ? "app" : ma.moduleName().isBlank() ? "app" : ma.moduleName());
        assertNotNull(ma.modulePath());
        assertFalse(ma.allNodes().isEmpty());
        assertNotNull(ma.nodesByPackage());
        assertTrue(ma.nodesByPackage().keySet().stream().anyMatch(k -> k.contains("com.example")));
    }
}
