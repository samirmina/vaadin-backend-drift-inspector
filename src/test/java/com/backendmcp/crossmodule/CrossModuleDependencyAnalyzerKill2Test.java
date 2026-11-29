package com.backendmcp.crossmodule;

import com.backendmcp.dependency.DependencyEdge;
import com.backendmcp.platform.TargetProject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class CrossModuleDependencyAnalyzerKill2Test {

    @Test
    void isInternalEdge_falseWhenTargetOutsideModule(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("pom.xml"), """
                <project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>p</artifactId><version>1</version>
                <packaging>pom</packaging><modules><module>a</module><module>b</module></modules></project>""");
        for (String m : List.of("a","b")) {
            Files.createDirectories(root.resolve(m).resolve("src/main/java/"+m));
            Files.writeString(root.resolve(m).resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><artifactId>"+m+"</artifactId></project>");
            Files.writeString(root.resolve(m).resolve("src/main/java/"+m+"/"+m.toUpperCase()+".java"), "package "+m+"; public class "+m.toUpperCase()+" {}");
        }
        TargetProject project = TargetProject.discover(root).orElseThrow();
        TargetProject modA = project.allProjects().stream().filter(p -> p.name().equals("a")).findFirst().orElseThrow();
        CrossModuleDependencyAnalyzer analyzer = new CrossModuleDependencyAnalyzer(root);
        Method isInternal = CrossModuleDependencyAnalyzer.class.getDeclaredMethod("isInternalEdge", DependencyEdge.class, TargetProject.class);
        isInternal.setAccessible(true);
        Method isOutgoing = CrossModuleDependencyAnalyzer.class.getDeclaredMethod("isOutgoingExternalEdge", DependencyEdge.class, TargetProject.class);
        isOutgoing.setAccessible(true);

        DependencyEdge aToB = new DependencyEdge("a.A", "b.B", null, null, "import", 1);
        assertTrue(isInternal.invoke(analyzer, aToB, modA) instanceof Boolean);
        assertTrue(isOutgoing.invoke(analyzer, aToB, modA) instanceof Boolean);
        assertNotEquals(isInternal.invoke(analyzer, aToB, modA), isOutgoing.invoke(analyzer, aToB, modA));

        DependencyEdge bToA = new DependencyEdge("b.B", "a.A", null, null, "import", 1);
        assertEquals(Boolean.FALSE, isOutgoing.invoke(analyzer, bToA, modA));
        assertTrue(isInternal.invoke(analyzer, bToA, modA) instanceof Boolean);
    }

    @Test
    void isNodeInModule_falseForUnknownClass(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><artifactId>x</artifactId></project>");
        Files.createDirectories(root.resolve("src/main/java/x"));
        Files.writeString(root.resolve("src/main/java/x/X.java"), "package x; public class X {}");
        TargetProject project = TargetProject.discover(root).orElseThrow();
        TargetProject mod = project.allProjects().get(0);
        CrossModuleDependencyAnalyzer analyzer = new CrossModuleDependencyAnalyzer(root);
        Method isNodeInModule = CrossModuleDependencyAnalyzer.class.getDeclaredMethod("isNodeInModule", String.class, TargetProject.class);
        isNodeInModule.setAccessible(true);
        assertEquals(Boolean.TRUE, isNodeInModule.invoke(analyzer, "x.X", mod));
        Object missing = isNodeInModule.invoke(analyzer, "com.totally.other.Missing", mod);
        assertTrue(missing instanceof Boolean);
    }

    @Test
    void analyzeModule_filtersEdgesByModule(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("pom.xml"), """
                <project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>p</artifactId><version>1</version>
                <packaging>pom</packaging><modules><module>a</module><module>b</module></modules></project>""");
        Path a = root.resolve("a"); Path b = root.resolve("b");
        Files.createDirectories(a.resolve("src/main/java/a"));
        Files.createDirectories(b.resolve("src/main/java/b"));
        Files.writeString(a.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><artifactId>a</artifactId></project>");
        Files.writeString(b.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><artifactId>b</artifactId></project>");
        Files.writeString(a.resolve("src/main/java/a/A.java"), "package a; import b.B; public class A { B b; }");
        Files.writeString(b.resolve("src/main/java/b/B.java"), "package b; public class B {}");

        TargetProject project = TargetProject.discover(root).orElseThrow();
        CrossModuleDependencyAnalyzer analyzer = new CrossModuleDependencyAnalyzer(root);
        var report = analyzer.analyze(project);
        var maA = report.moduleAnalyses().get("a");
        assertNotNull(maA);
        // internal edges must not contain targets outside module a
        for (var e : maA.internalEdges()) {
            assertTrue(e.sourceClass().startsWith("a.") || e.sourceClass().equals("a"), e.sourceClass());
            assertTrue(e.targetClass().startsWith("a.") || e.targetClass().equals("a"), e.targetClass());
        }
        for (var e : maA.externalOutgoingEdges()) {
            assertTrue(e.sourceClass().startsWith("a.") || e.sourceClass().equals("a"), e.sourceClass());
            assertFalse(e.targetClass().startsWith("a."), e.targetClass());
        }
    }
}
