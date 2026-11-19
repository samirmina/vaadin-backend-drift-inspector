package com.backendmcp.dependency;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DependencyAnalyzerTargetedTest {

    @Test
    void catchClauseEdge() throws Exception {
        Path dir = Files.createTempDirectory("da-catch-");
        Path pkgDir = dir.resolve("com/example");
        Files.createDirectories(pkgDir);
        Files.writeString(pkgDir.resolve("Boom.java"), """
            package com.example;
            public class Boom extends Exception { }
            """);
        Files.writeString(pkgDir.resolve("User.java"), """
            package com.example;
            public class User {
                public void run() {
                    try { } catch (Boom b) { }
                }
            }
            """);
        DependencyModel model = new DependencyAnalyzer(dir).analyze(dir);
        boolean hasCatch = model.edges().stream().anyMatch(e ->
            "type_reference".equals(e.dependencyType())
            && "catch-param".equals(e.sourceMethod())
            && e.targetClass().endsWith("Boom"));
        assertTrue(hasCatch, "expected catch-param edge to Boom, edges=" + model.edges());
    }

    @Test
    void localVarAndGenericArgEdges() throws Exception {
        Path dir = Files.createTempDirectory("da-local-");
        Path pkgDir = dir.resolve("com/example");
        Files.createDirectories(pkgDir);
        Files.writeString(pkgDir.resolve("Item.java"), """
            package com.example;
            public class Item { }
            """);
        Files.writeString(pkgDir.resolve("Box.java"), """
            package com.example;
            public class Box { }
            """);
        Files.writeString(pkgDir.resolve("Svc.java"), """
            package com.example;
            import java.util.List;
            public class Svc {
                public void m(List<Box> boxes) {
                    Box local = null;
                }
            }
            """);
        DependencyModel model = new DependencyAnalyzer(dir).analyze(dir);
        boolean hasLocal = model.edges().stream().anyMatch(e ->
            "type_reference".equals(e.dependencyType())
            && e.sourceMethod() != null && e.sourceMethod().startsWith("local-var")
            && e.targetClass().endsWith("Box"));
        assertTrue(hasLocal, "expected local-var* edge to Box, edges=" + model.edges());
        boolean hasParamGenericArg = model.edges().stream().anyMatch(e ->
            "type_reference".equals(e.dependencyType())
            && "param-type-generic-arg".equals(e.sourceMethod())
            && e.targetClass().endsWith("Box"));
        assertTrue(hasParamGenericArg, "expected param-type-generic-arg edge to Box, edges=" + model.edges());
    }

    @Test
    void annotationValueClassEdge() throws Exception {
        Path dir = Files.createTempDirectory("da-ann-");
        Path pkgDir = dir.resolve("com/example");
        Files.createDirectories(pkgDir);
        Files.writeString(pkgDir.resolve("Anno.java"), """
            package com.example;
            public @interface Anno { Class<?> value(); }
            """);
        Files.writeString(pkgDir.resolve("Tgt.java"), """
            package com.example;
            public class Tgt { }
            """);
        Files.writeString(pkgDir.resolve("Use.java"), """
            package com.example;
            @Anno(Tgt.class)
            public class Use { }
            """);
        DependencyModel model = new DependencyAnalyzer(dir).analyze(dir);
        boolean hasAnnVal = model.edges().stream().anyMatch(e ->
            "annotation".equals(e.dependencyType())
            && e.sourceMethod() != null && e.sourceMethod().contains("annotation-value")
            && e.targetClass().endsWith("Tgt"));
        assertTrue(hasAnnVal, "expected annotation-value* edge to Tgt, edges=" + model.edges());
    }

    @Test
    void throwsGenericArgEdge() throws Exception {
        Path dir = Files.createTempDirectory("da-throws-");
        Path pkgDir = dir.resolve("com/example");
        Files.createDirectories(pkgDir);
        Files.writeString(pkgDir.resolve("Inner.java"), """
            package com.example;
            public class Inner extends Exception { }
            """);
        Files.writeString(pkgDir.resolve("Wrapper.java"), """
            package com.example;
            public class Wrapper<T extends Exception> extends Exception { }
            """);
        Files.writeString(pkgDir.resolve("Thrower.java"), """
            package com.example;
            public class Thrower {
                public void go() throws Wrapper<Inner> { }
            }
            """);
        DependencyModel model = new DependencyAnalyzer(dir).analyze(dir);
        boolean hasThrowsGenericArg = model.edges().stream().anyMatch(e ->
            "type_reference".equals(e.dependencyType())
            && "throws-generic-arg".equals(e.sourceMethod())
            && e.targetClass().endsWith("Inner"));
        assertTrue(hasThrowsGenericArg, "expected throws-generic-arg edge to Inner, edges=" + model.edges());
    }

    @Test
    void annotationValueTypeGenericArgEdge() throws Exception {
        Path dir = Files.createTempDirectory("da-ann-g-");
        Path pkgDir = dir.resolve("com/example");
        Files.createDirectories(pkgDir);
        Files.writeString(pkgDir.resolve("Holder.java"), """
            package com.example;
            public class Holder { }
            """);
        Files.writeString(pkgDir.resolve("Wrap.java"), """
            package com.example;
            public class Wrap<T> { }
            """);
        Files.writeString(pkgDir.resolve("Anno2.java"), """
            package com.example;
            public @interface Anno2 { Class<?> value(); }
            """);
        Files.writeString(pkgDir.resolve("Use2.java"), """
            package com.example;
            @Anno2(Wrap.class)
            public class Use2 { }
            """);
        DependencyModel model = new DependencyAnalyzer(dir).analyze(dir);
        boolean hasAnn = model.edges().stream().anyMatch(e ->
            "annotation".equals(e.dependencyType())
            && e.sourceMethod() != null && e.sourceMethod().startsWith("annotation-value"));
        assertTrue(hasAnn, "expected annotation-value* edge present, edges=" + model.edges());
    }

    @Test
    void foreachLocalVarEdge() throws Exception {
        Path dir = Files.createTempDirectory("da-fe-");
        Path pkgDir = dir.resolve("com/example");
        Files.createDirectories(pkgDir);
        Files.writeString(pkgDir.resolve("Elem.java"), """
            package com.example;
            public class Elem { }
            """);
        Files.writeString(pkgDir.resolve("Looper.java"), """
            package com.example;
            import java.util.List;
            public class Looper {
                public void go(List<Elem> list) {
                    for (Elem e : list) { }
                }
            }
            """);
        DependencyModel model = new DependencyAnalyzer(dir).analyze(dir);
        boolean hasFe = model.edges().stream().anyMatch(e ->
            "type_reference".equals(e.dependencyType())
            && e.sourceMethod() != null && e.sourceMethod().startsWith("local-var")
            && e.targetClass().endsWith("Elem"));
        assertTrue(hasFe, "expected local-var* edge from for-each to Elem, edges=" + model.edges());
    }

    @Test
    void ambiguousSimpleNameCollisionIsIgnored() throws Exception {
        Path dir = Files.createTempDirectory("da-ambig-");
        Path pkg1 = dir.resolve("com/a");
        Path pkg2 = dir.resolve("com/b");
        Files.createDirectories(pkg1);
        Files.createDirectories(pkg2);
        Files.writeString(pkg1.resolve("Shared.java"), """
            package com.a;
            public class Shared { }
            """);
        Files.writeString(pkg2.resolve("Shared.java"), """
            package com.b;
            public class Shared { }
            """);
        Files.writeString(pkg1.resolve("UserA.java"), """
            package com.a;
            public class UserA {
                public void m(Shared s) { }
            }
            """);
        DependencyModel model = new DependencyAnalyzer(dir).analyze(dir);
        boolean hasAmbiguousResolved = model.edges().stream().anyMatch(e ->
            "type_reference".equals(e.dependencyType())
            && (e.targetClass().equals("com.a.Shared") || e.targetClass().equals("com.b.Shared"))
            && (e.sourceMethod() != null && (e.sourceMethod().contains("param") || e.sourceMethod().contains("s"))));
        assertFalse(hasAmbiguousResolved, "expected no resolved edge to ambiguous Shared, edges=" + model.edges());
    }
}
