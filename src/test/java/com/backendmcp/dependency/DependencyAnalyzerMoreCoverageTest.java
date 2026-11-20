package com.backendmcp.dependency;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class DependencyAnalyzerMoreCoverageTest {

    @Test
    void classifyClassCoversAnnotationAndNameBranches() throws Exception {
        Path dir = Files.createTempDirectory("da-classify-");
        Files.createDirectories(dir.resolve("com/cls/dto"));
        Files.createDirectories(dir.resolve("com/cls/model"));

        Files.writeString(dir.resolve("com/cls/Ctrl.java"), """
            package com.cls;
            @RestController
            public class Ctrl { }
            """);
        Files.writeString(dir.resolve("com/cls/Repo.java"), """
            package com.cls;
            @Repository
            public class Repo { }
            """);
        Files.writeString(dir.resolve("com/cls/Svc.java"), """
            package com.cls;
            @Service
            public class Svc { }
            """);
        Files.writeString(dir.resolve("com/cls/Ent.java"), """
            package com.cls;
            @Entity
            public class Ent { }
            """);
        Files.writeString(dir.resolve("com/cls/UserRequest.java"), """
            package com.cls;
            @Data
            public class UserRequest { }
            """);
        Files.writeString(dir.resolve("com/cls/PlainRequest.java"), """
            package com.cls;
            public class PlainRequest { }
            """);
        Files.writeString(dir.resolve("com/cls/SomeModel.java"), """
            package com.cls;
            public class SomeModel { }
            """);
        Files.writeString(dir.resolve("com/cls/dto/InPkg.java"), """
            package com.cls.dto;
            public class InPkg { }
            """);
        Files.writeString(dir.resolve("com/cls/model/InModelPkg.java"), """
            package com.cls.model;
            public class InModelPkg { }
            """);
        Files.writeString(dir.resolve("com/cls/IThing.java"), """
            package com.cls;
            @FunctionalInterface
            public interface IThing { void run(); }
            """);

        DependencyModel model = new DependencyAnalyzer(dir).analyze(dir);
        assertEquals("controller", typeOf(model, "com.cls.Ctrl"));
        assertEquals("repository", typeOf(model, "com.cls.Repo"));
        assertEquals("service", typeOf(model, "com.cls.Svc"));
        assertEquals("entity", typeOf(model, "com.cls.Ent"));
        assertEquals("dto", typeOf(model, "com.cls.UserRequest"));
        assertEquals("dto", typeOf(model, "com.cls.PlainRequest"));
        assertEquals("dto", typeOf(model, "com.cls.SomeModel"));
        assertEquals("dto", typeOf(model, "com.cls.dto.InPkg"));
        assertEquals("dto", typeOf(model, "com.cls.model.InModelPkg"));
        assertEquals("interface", typeOf(model, "com.cls.IThing"));
    }

    @Test
    void coversScopeResolutionMethodFieldBeanAndDeclaredTypeBranches() throws Exception {
        Path dir = Files.createTempDirectory("da-scope-");
        Path pkg = dir.resolve("com/sc");
        Files.createDirectories(pkg);

        Files.writeString(pkg.resolve("Target.java"), """
            package com.sc;
            public class Target {
                public static String F = "x";
                public static void call() {}
            }
            """);
        Files.writeString(pkg.resolve("Other.java"), """
            package com.sc;
            public class Other extends RuntimeException { }
            """);
        Files.writeString(pkg.resolve("Base.java"), """
            package com.sc;
            public class Base { }
            """);
        Files.writeString(pkg.resolve("Marker.java"), """
            package com.sc;
            import java.lang.annotation.*;
            @Retention(RetentionPolicy.RUNTIME)
            @Target({ElementType.TYPE, ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER, ElementType.CONSTRUCTOR})
            public @interface Marker { Class<?> value() default Other.class; }
            """);
        Files.writeString(pkg.resolve("EnumT.java"), """
            package com.sc;
            @Marker(Other.class)
            public enum EnumT { A }
            """);
        Files.writeString(pkg.resolve("User.java"), """
            package com.sc;
            import java.util.*;
            @Marker(Other.class)
            public class User extends Base {
                @Marker(Other.class)
                Target f;
                public User(@Marker(Other.class) Target p) throws Other { }
                @Marker(Other.class)
                public List<Target> m(@Marker(Other.class) List<Target> p) throws Other {
                    Target.call();
                    String x = Target.F;
                    List<Target> l = new ArrayList<>();
                    for (Target t : l) { }
                    try (java.io.StringReader r = new java.io.StringReader("")) { } catch (Exception e) { }
                    try { throw new Other(); } catch (Other o) { }
                    return l;
                }
            }
            """);
        Files.writeString(pkg.resolve("BeanCfg.java"), """
            package com.sc;
            @Configuration
            public class BeanCfg {
                @Bean
                public Target bean() { return new Target(); }
                @Bean
                public void voidBean() { }
            }
            """);

        DependencyModel model = new DependencyAnalyzer(dir).analyze(dir);
        assertTrue(model.edges().stream().anyMatch(e -> "method_call".equals(e.dependencyType()) && e.targetClass().endsWith("Target")),
                "expected method_call edge to Target: " + model.edges());
        assertTrue(model.edges().stream().anyMatch(e -> "field_access".equals(e.dependencyType()) && e.targetClass().endsWith("Target")),
                "expected field_access edge to Target: " + model.edges());
        assertTrue(model.edges().stream().anyMatch(e -> "annotation".equals(e.dependencyType())),
                "expected annotation edges: " + model.edges());
        assertTrue(model.edges().stream().anyMatch(e ->
                        "type_reference".equals(e.dependencyType())
                                && ("bean-return".equals(e.sourceMethod()) || ("return-type".equals(e.sourceMethod()) && "bean".equals(e.targetMethod())))
                                && e.targetClass().endsWith("Target")),
                "expected bean/return-type edge: " + model.edges());
        assertTrue(model.edges().stream().anyMatch(e -> "inheritance".equals(e.dependencyType()) && e.targetClass().endsWith("Base")),
                "expected inheritance edge to Base: " + model.edges());
        assertTrue(model.nodes().stream().anyMatch(n -> "com.sc.EnumT".equals(n.className())),
                "enum node expected");
    }

    @Test
    void resolveTypeNameToClassSingleArgAndScopeNullEmpty() throws Exception {
        Path dir = Files.createTempDirectory("da-resolve-");
        Path pkg = dir.resolve("com/r");
        Files.createDirectories(pkg);
        Files.writeString(pkg.resolve("A.java"), "package com.r; public class A {}");
        Files.writeString(pkg.resolve("B.java"), "package com.r; public class B { void m(){ String s = null; } }");
        DependencyAnalyzer analyzer = new DependencyAnalyzer(dir);
        DependencyModel model = analyzer.analyze(dir);
        assertNotNull(model);

        var m1 = DependencyAnalyzer.class.getDeclaredMethod("resolveTypeNameToClass", String.class, java.util.Set.class);
        m1.setAccessible(true);
        java.util.Set<String> names = new java.util.HashSet<>(java.util.List.of("com.r.A"));
        assertEquals("com.r.A", m1.invoke(analyzer, "A", names));
        assertNull(m1.invoke(analyzer, "int", names));
        assertNull(m1.invoke(analyzer, "String", names));

        var m2 = DependencyAnalyzer.class.getDeclaredMethod("resolveScopeToClass", String.class, java.util.Set.class);
        m2.setAccessible(true);
        assertNull(m2.invoke(analyzer, null, names));
        assertNull(m2.invoke(analyzer, "", names));
        assertNull(m2.invoke(analyzer, "   ", names));
        assertEquals("com.r.A", m2.invoke(analyzer, "com.r.A", names));
        assertEquals("com.r.A", m2.invoke(analyzer, "com.other.A", names));
        // simple-name resolution falls back to known class with same simple name
        assertEquals("com.r.A", m2.invoke(analyzer, "com.r.pkg.A", names));
        assertEquals("com.r.A", m2.invoke(analyzer, "java.lang.A", names));
    }

    @Test
    void dedupeAndCycleAndMultiModuleRootsBranches() throws Exception {
        Path root1 = Files.createTempDirectory("da-mm1-");
        Path root2 = Files.createTempDirectory("da-mm2-");
        Path p1 = root1.resolve("com/mm"); Files.createDirectories(p1);
        Path p2 = root2.resolve("com/mm"); Files.createDirectories(p2);
        Files.writeString(p1.resolve("A.java"), "package com.mm; public class A { void m(B b){ b.x(); b.x(); } }");
        Files.writeString(p1.resolve("B.java"), "package com.mm; public class B { void x(){ new A(); } }");
        Files.writeString(p2.resolve("C.java"), "package com.mm; public enum C { X }");
        DependencyAnalyzer analyzer = new DependencyAnalyzer(java.util.List.of(root1, root2));
        DependencyModel model = analyzer.analyze(java.util.List.of(root1, root2));
        assertTrue(model.nodes().stream().anyMatch(n -> "com.mm.C".equals(n.className())));
        assertTrue(model.totalClasses() >= 3);
        assertNotNull(model.cycles());
    }

    private static String typeOf(DependencyModel model, String className) {
        return model.nodes().stream()
                .filter(n -> className.equals(n.className()))
                .map(DependencyNode::type)
                .findFirst()
                .orElse(null);
    }
}
