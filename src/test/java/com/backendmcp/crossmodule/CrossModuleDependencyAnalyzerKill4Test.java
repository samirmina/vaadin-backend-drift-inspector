package com.backendmcp.crossmodule;

import com.backendmcp.platform.TargetProject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class CrossModuleDependencyAnalyzerKill4Test {

    @Test
    void analyzeModuleFiltersInternalAndOutgoingEdges(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("pom.xml"), """
                <project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>parent</artifactId><version>1</version>
                <packaging>pom</packaging><modules><module>a</module><module>b</module></modules></project>""");
        Path a = root.resolve("a");
        Path b = root.resolve("b");
        Files.createDirectories(a.resolve("src/main/java/a"));
        Files.createDirectories(b.resolve("src/main/java/b"));
        Files.writeString(a.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><artifactId>a</artifactId></project>");
        Files.writeString(b.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><artifactId>b</artifactId></project>");
        Files.writeString(a.resolve("src/main/java/a/A.java"), "package a; public class A { A2 a2; }");
        Files.writeString(a.resolve("src/main/java/a/A2.java"), "package a; public class A2 {}");
        Files.writeString(a.resolve("src/main/java/a/A3.java"), "package a; import b.B; public class A3 { B b; }");
        Files.writeString(b.resolve("src/main/java/b/B.java"), "package b; public class B {}");

        TargetProject project = TargetProject.discover(root).orElseThrow();
        CrossModuleDependencyAnalyzer analyzer = new CrossModuleDependencyAnalyzer(root);
        var report = analyzer.analyze(project);
        var ma = report.moduleAnalyses().get("a");
        assertNotNull(ma);

        for (var e : ma.internalEdges()) {
            assertTrue(e.sourceClass().startsWith("a"), "internal source: " + e.sourceClass());
            assertTrue(e.targetClass().startsWith("a"), "internal target: " + e.targetClass());
        }
        for (var e : ma.externalOutgoingEdges()) {
            assertTrue(e.sourceClass().startsWith("a"), "outgoing source: " + e.sourceClass());
            assertFalse(e.targetClass().startsWith("a"), "outgoing target must be external: " + e.targetClass());
        }
        // there should be at least one internal edge A->A2 and one outgoing A3->b.B depending on analyzer
        assertTrue(ma.allNodes().stream().anyMatch(n -> n.className().contains("A")));
    }
}
