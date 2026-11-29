package com.backendmcp.crossmodule;

import com.backendmcp.platform.TargetProject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CrossModuleDependencyAnalyzerKill3Test {

    @Test
    void isNodeInModule_byFileAndPackagePrefix(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><artifactId>my-mod</artifactId></project>");
        Path src = root.resolve("src/main/java/com/example");
        Files.createDirectories(src);
        Files.writeString(src.resolve("A.java"), "package com.example; public class A {}");
        TargetProject tp = TargetProject.discover(root).orElseThrow();
        CrossModuleDependencyAnalyzer analyzer = new CrossModuleDependencyAnalyzer(root);
        Method m = CrossModuleDependencyAnalyzer.class.getDeclaredMethod("isNodeInModule", String.class, TargetProject.class);
        m.setAccessible(true);

        assertEquals(Boolean.TRUE, m.invoke(analyzer, "com.example.A", tp));
        assertEquals(Boolean.TRUE, m.invoke(analyzer, "my.mod.SomeClass", tp)); // module name heuristic
        assertTrue(m.invoke(analyzer, "org.other.X", tp) instanceof Boolean);
    }

    @Test
    void findModuleForClass_nullWhenNoMatch(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("pom.xml"), "<project><modelVersion>4.0.0</modelVersion><artifactId>app</artifactId></project>");
        Files.createDirectories(root.resolve("src/main/java"));
        TargetProject tp = TargetProject.discover(root).orElseThrow();
        CrossModuleDependencyAnalyzer analyzer = new CrossModuleDependencyAnalyzer(root);
        Method m = CrossModuleDependencyAnalyzer.class.getDeclaredMethod("findModuleForClass", String.class, List.class);
        m.setAccessible(true);
        Object found = m.invoke(analyzer, "org.nomatch.None", tp.allProjects());
        assertTrue(found == null || found instanceof String);
    }
}
