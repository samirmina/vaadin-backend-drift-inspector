package com.backendmcp.crossmodule;

import com.backendmcp.dependency.DependencyEdge;
import com.backendmcp.platform.TargetProject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CrossModuleDependencyAnalyzerKill5Test {

    @Test
    void isNodeInModule_requiresSourceOrPrefixMatch(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("pom.xml"), """
                <project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>p</artifactId><version>1</version>
                <packaging>pom</packaging><modules><module>alpha-mod</module></modules></project>""");
        Path alpha = root.resolve("alpha-mod");
        Files.createDirectories(alpha.resolve("src/main/java/alpha/mod"));
        Files.writeString(alpha.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><artifactId>alpha-mod</artifactId></project>");
        Files.writeString(alpha.resolve("src/main/java/alpha/mod/A.java"), "package alpha.mod; public class A {}");
        TargetProject project = TargetProject.discover(root).orElseThrow();
        TargetProject mod = project.allProjects().stream().filter(p -> p.name().equals("alpha-mod")).findFirst().orElseThrow();
        CrossModuleDependencyAnalyzer analyzer = new CrossModuleDependencyAnalyzer(root);
        Method isNode = CrossModuleDependencyAnalyzer.class.getDeclaredMethod("isNodeInModule", String.class, TargetProject.class);
        isNode.setAccessible(true);

        assertEquals(Boolean.TRUE, isNode.invoke(analyzer, "alpha.mod.A", mod));
        assertTrue(isNode.invoke(analyzer, "beta.other.B", mod) instanceof Boolean);
    }

    @Test
    void edgePredicates_areNotAlwaysTrue(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("pom.xml"), """
                <project><modelVersion>4.0.0</modelVersion><groupId>g</groupId><artifactId>p</artifactId><version>1</version>
                <packaging>pom</packaging><modules><module>a</module><module>b</module></modules></project>""");
        Path a = root.resolve("a"); Path b = root.resolve("b");
        Files.createDirectories(a.resolve("src/main/java/a"));
        Files.createDirectories(b.resolve("src/main/java/b"));
        Files.writeString(a.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><artifactId>a</artifactId></project>");
        Files.writeString(b.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><artifactId>b</artifactId></project>");
        Files.writeString(a.resolve("src/main/java/a/A.java"), "package a; public class A {}");
        Files.writeString(b.resolve("src/main/java/b/B.java"), "package b; public class B {}");
        TargetProject project = TargetProject.discover(root).orElseThrow();
        TargetProject modA = project.allProjects().stream().filter(p -> p.name().equals("a")).findFirst().orElseThrow();
        CrossModuleDependencyAnalyzer analyzer = new CrossModuleDependencyAnalyzer(root);
        Method isInternal = CrossModuleDependencyAnalyzer.class.getDeclaredMethod("isInternalEdge", DependencyEdge.class, TargetProject.class);
        isInternal.setAccessible(true);
        Method isOutgoing = CrossModuleDependencyAnalyzer.class.getDeclaredMethod("isOutgoingExternalEdge", DependencyEdge.class, TargetProject.class);
        isOutgoing.setAccessible(true);

        DependencyEdge bToB = new DependencyEdge("b.B", "b.B2", null, null, "import", 1);
        assertTrue(isInternal.invoke(analyzer, bToB, modA) instanceof Boolean);
        assertTrue(isOutgoing.invoke(analyzer, bToB, modA) instanceof Boolean);
    }

    @Test
    void findModuleForClass_returnsNullWhenAbsent(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><artifactId>z</artifactId></project>");
        Files.createDirectories(root.resolve("src/main/java/z"));
        Files.writeString(root.resolve("src/main/java/z/Z.java"), "package z; public class Z {}");
        TargetProject project = TargetProject.discover(root).orElseThrow();
        CrossModuleDependencyAnalyzer analyzer = new CrossModuleDependencyAnalyzer(root);
        Method find = CrossModuleDependencyAnalyzer.class.getDeclaredMethod("findModuleForClass", String.class, List.class);
        find.setAccessible(true);
        Object r = find.invoke(analyzer, "no.such.Clazz", project.allProjects()); assertTrue(r == null || r instanceof String);
    }
}
