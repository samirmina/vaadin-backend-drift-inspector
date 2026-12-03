package com.backendmcp.dependency;

import com.backendmcp.config.DriftInspectorConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class DependencyAnalyzerHardeningTest {

    @TempDir
    Path tempDir;

    @Test
    void analyzeNullAndEmptyRootsAreSafe() throws Exception {
        Path pkg = tempDir.resolve("com/hard");
        Files.createDirectories(pkg);
        Files.writeString(pkg.resolve("A.java"), "package com.hard; public class A {}");
        DependencyAnalyzer analyzer = new DependencyAnalyzer(tempDir);

        DependencyModel nullList = analyzer.analyze((List<Path>) null);
        assertNotNull(nullList);
        assertTrue(nullList.nodes().stream().anyMatch(n -> "com.hard.A".equals(n.className())));

        DependencyModel emptyList = analyzer.analyze(List.of());
        assertNotNull(emptyList);
        assertTrue(emptyList.nodes().stream().anyMatch(n -> "com.hard.A".equals(n.className())));

        DependencyModel withNullRoot = analyzer.analyze((List<Path>) null, null);
        assertNotNull(withNullRoot);
    }

    @Test
    void configOverloadsPreserveDefaultBehavior() throws Exception {
        Path pkg = tempDir.resolve("com/cfg");
        Files.createDirectories(pkg);
        Files.writeString(pkg.resolve("A.java"), "package com.cfg; public class A { B b; }");
        Files.writeString(pkg.resolve("B.java"), "package com.cfg; public class B {}");

        DependencyAnalyzer analyzer = new DependencyAnalyzer(tempDir);
        DependencyModel noCfg = analyzer.analyze(tempDir);
        DependencyModel withCfg = analyzer.analyze(tempDir, new DriftInspectorConfig());
        DependencyModel listCfg = analyzer.analyze(List.of(tempDir), new DriftInspectorConfig());

        assertEquals(noCfg.totalClasses(), withCfg.totalClasses());
        assertEquals(noCfg.totalDependencies(), withCfg.totalDependencies());
        assertEquals(noCfg.totalClasses(), listCfg.totalClasses());
        assertEquals(noCfg.totalDependencies(), listCfg.totalDependencies());
        assertTrue(withCfg.edges().stream().anyMatch(e -> e.sourceClass().equals("com.cfg.A") && e.targetClass().equals("com.cfg.B")));
    }

    @Test
    void dedupeKeyIncludesMethodsAndMergesCallCount() throws Exception {
        Path pkg = tempDir.resolve("com/dedupe2");
        Files.createDirectories(pkg);
        Files.writeString(pkg.resolve("T.java"), "package com.dedupe2; public class T { static void a(){} static void b(){} }");
        Files.writeString(pkg.resolve("C.java"), """
            package com.dedupe2;
            public class C {
                void m() { T.a(); T.a(); T.b(); }
            }
            """);
        DependencyModel model = new DependencyAnalyzer(tempDir).analyze(tempDir);
        List<DependencyEdge> a = model.edges().stream()
                .filter(e -> e.sourceClass().equals("com.dedupe2.C") && e.targetClass().equals("com.dedupe2.T"))
                .filter(e -> "method_call".equals(e.dependencyType()) && "a".equals(e.targetMethod()))
                .toList();
        List<DependencyEdge> b = model.edges().stream()
                .filter(e -> e.sourceClass().equals("com.dedupe2.C") && e.targetClass().equals("com.dedupe2.T"))
                .filter(e -> "method_call".equals(e.dependencyType()) && "b".equals(e.targetMethod()))
                .toList();
        assertEquals(1, a.size(), "a edges: " + a);
        assertEquals(2, a.get(0).callCount());
        assertEquals(1, b.size(), "b edges: " + b);
        assertEquals(1, b.get(0).callCount());
    }

    @Test
    void cycleDetectionReportsCyclePathAndNoSelfEdges() throws Exception {
        Path pkg = tempDir.resolve("com/cyc2");
        Files.createDirectories(pkg);
        Files.writeString(pkg.resolve("A.java"), "package com.cyc2; public class A { B b; void m(){ b.m(); } }");
        Files.writeString(pkg.resolve("B.java"), "package com.cyc2; public class B { C c; void m(){ c.m(); } }");
        Files.writeString(pkg.resolve("C.java"), "package com.cyc2; public class C { A a; void m(){ a.m(); } }");
        Files.writeString(pkg.resolve("Self.java"), "package com.cyc2; public class Self { Self s; void m(){ s.m(); this.toString(); } }");

        DependencyModel model = new DependencyAnalyzer(tempDir).analyze(tempDir);
        assertTrue(model.circularDependencies() >= 1);
        assertFalse(model.cycles().isEmpty());
        boolean hasThreeNodeCycle = model.cycles().values().stream().anyMatch(c -> c.contains("com.cyc2.A") && c.contains("com.cyc2.B") && c.contains("com.cyc2.C"));
        assertTrue(hasThreeNodeCycle, "cycles: " + model.cycles());
        assertTrue(model.edges().stream().noneMatch(e -> e.sourceClass().equals(e.targetClass())), "self edges: " + model.edges());
    }

    @Test
    void resolveTypeNameToClassRejectsNoiseAndPrimitives() throws Exception {
        Path pkg = tempDir.resolve("com/res2");
        Files.createDirectories(pkg);
        Files.writeString(pkg.resolve("A.java"), "package com.res2; public class A {}");
        DependencyAnalyzer analyzer = new DependencyAnalyzer(tempDir);
        analyzer.analyze(tempDir);
        var m = DependencyAnalyzer.class.getDeclaredMethod("resolveTypeNameToClass", String.class, Set.class, String.class);
        m.setAccessible(true);
        Set<String> names = Set.of("com.res2.A");

        for (String noise : List.of("List", "Map", "Set", "Optional", "String", "Object", "Exception", "RuntimeException", "ResponseEntity", "Logger")) {
            assertNull(m.invoke(analyzer, noise, names, "com.res2"), noise);
        }
        for (String prim : List.of("int", "boolean", "long", "double", "void", "var")) {
            assertNull(m.invoke(analyzer, prim, names, "com.res2"), prim);
        }
        assertNull(m.invoke(analyzer, "lowercase", names, "com.res2"));
        assertNull(m.invoke(analyzer, "java.util.List", names, "com.res2"));
        assertEquals("com.res2.A", m.invoke(analyzer, "A", names, "com.res2"));
        assertNull(m.invoke(analyzer, null, names, "com.res2"));
        assertNull(m.invoke(analyzer, "", names, "com.res2"));
        assertNull(m.invoke(analyzer, "  ", names, "com.res2"));
        assertNull(m.invoke(analyzer, "java.util.Unknown", names, "com.res2"));
        assertEquals("com.res2.A", m.invoke(analyzer, "com.res2.A", names, "com.res2"));
        assertEquals("com.res2.A", m.invoke(analyzer, "A[]", names, "com.res2"));
        assertNull(m.invoke(analyzer, "List<A>", names, "com.res2"));
    }

    @Test
    void resolveTypeNameAmbiguityPrefersSamePackage() throws Exception {
        Path p1 = tempDir.resolve("p1").resolve("com/a");
        Path p2 = tempDir.resolve("p2").resolve("com/b");
        Files.createDirectories(p1);
        Files.createDirectories(p2);
        Files.writeString(p1.resolve("X.java"), "package com.a; public class X {}");
        Files.writeString(p2.resolve("X.java"), "package com.b; public class X {}");
        DependencyAnalyzer analyzer = new DependencyAnalyzer(List.of(tempDir.resolve("p1"), tempDir.resolve("p2")));
        analyzer.analyze(List.of(tempDir.resolve("p1"), tempDir.resolve("p2")));
        var m = DependencyAnalyzer.class.getDeclaredMethod("resolveTypeNameToClass", String.class, Set.class, String.class);
        m.setAccessible(true);
        Set<String> names = Set.of("com.a.X", "com.b.X");
        assertEquals("com.a.X", m.invoke(analyzer, "X", names, "com.a"));
        assertEquals("com.b.X", m.invoke(analyzer, "X", names, "com.b"));
        assertNull(m.invoke(analyzer, "X", names, "com.c"));
    }

    @Test
    void classifyClassRecognizesCommonTypes() throws Exception {
        Path pkg = tempDir.resolve("com/cls");
        Files.createDirectories(pkg);
        Files.writeString(pkg.resolve("MyController.java"), "package com.cls; @RestController class MyController {}");
        Files.writeString(pkg.resolve("MyService.java"), "package com.cls; @Service class MyService {}");
        Files.writeString(pkg.resolve("MyRepo.java"), "package com.cls; @Repository interface MyRepo {}");
        Files.writeString(pkg.resolve("MyEntity.java"), "package com.cls; @Entity class MyEntity {}");
        Files.writeString(pkg.resolve("UserDto.java"), "package com.cls; class UserDto {}");
        Files.writeString(pkg.resolve("Plain.java"), "package com.cls; class Plain {}");
        DependencyAnalyzer analyzer = new DependencyAnalyzer(tempDir);
        DependencyModel model = analyzer.analyze(tempDir);
        Map<String,String> types = new java.util.HashMap<>();
        model.nodes().forEach(n -> types.put(n.className(), n.type()));
        assertEquals("controller", types.get("com.cls.MyController"));
        assertEquals("service", types.get("com.cls.MyService"));
        assertEquals("interface", types.get("com.cls.MyRepo")); // classifyClass: interface check precedes annotation check
        assertEquals("entity", types.get("com.cls.MyEntity"));
        assertEquals("dto", types.get("com.cls.UserDto"));
        assertEquals("other", types.get("com.cls.Plain"));
    }

    @Test
    void resolveScopeToClassHandlesNullEmptyAndQualified() throws Exception {
        Path pkg = tempDir.resolve("com/scope2");
        Files.createDirectories(pkg);
        Files.writeString(pkg.resolve("A.java"), "package com.scope2; public class A { static void x(){} }");
        DependencyAnalyzer analyzer = new DependencyAnalyzer(tempDir);
        analyzer.analyze(tempDir);
        var m = DependencyAnalyzer.class.getDeclaredMethod("resolveScopeToClass", String.class, Set.class);
        m.setAccessible(true);
        Set<String> names = Set.of("com.scope2.A");

        assertNull(m.invoke(analyzer, null, names));
        assertNull(m.invoke(analyzer, "", names));
        assertNull(m.invoke(analyzer, "  \t ", names));
        assertNull(m.invoke(analyzer, "unknown.Thing", names));
        assertEquals("com.scope2.A", m.invoke(analyzer, "A", names));
        assertEquals("com.scope2.A", m.invoke(analyzer, "com.scope2.A", names));
        assertEquals("com.scope2.A", m.invoke(analyzer, "pkg.A", names));
    }

    @Test
    void classifyClassPrecedenceAndDtoHeuristics() throws Exception {
        Path pkg = tempDir.resolve("com/types2");
        Files.createDirectories(pkg.resolve("dto"));
        Files.createDirectories(pkg.resolve("model"));
        Files.writeString(pkg.resolve("C.java"), "package com.types2; @RestController public class C {}");
        Files.writeString(pkg.resolve("S.java"), "package com.types2; @Service public class S {}");
        Files.writeString(pkg.resolve("R.java"), "package com.types2; @Repository public class R {}");
        Files.writeString(pkg.resolve("E.java"), "package com.types2; @Entity public class E {}");
        Files.writeString(pkg.resolve("I.java"), "package com.types2; public interface I {}");
        Files.writeString(pkg.resolve("Req.java"), "package com.types2; public class Req extends Object {}".replace("Req", "UserRequest"));
        Files.writeString(pkg.resolve("Model.java"), "package com.types2; public class SomeModel {}");
        Files.writeString(pkg.resolve("dto/D.java"), "package com.types2.dto; public class D {}");
        Files.writeString(pkg.resolve("model/M.java"), "package com.types2.model; public class M {}");
        Files.writeString(pkg.resolve("LombokDto.java"), "package com.types2; @Data public class LombokDto {}");
        Files.writeString(pkg.resolve("LombokPlain.java"), "package com.types2; @Data public class LombokPlain {}");

        DependencyModel model = new DependencyAnalyzer(tempDir).analyze(tempDir);
        assertEquals("controller", nodeType(model, "com.types2.C"));
        assertEquals("service", nodeType(model, "com.types2.S"));
        assertEquals("repository", nodeType(model, "com.types2.R"));
        assertEquals("entity", nodeType(model, "com.types2.E"));
        assertEquals("interface", nodeType(model, "com.types2.I"));
        assertEquals("dto", nodeType(model, "com.types2.UserRequest"));
        assertEquals("dto", nodeType(model, "com.types2.SomeModel"));
        assertEquals("dto", nodeType(model, "com.types2.dto.D"));
        assertEquals("dto", nodeType(model, "com.types2.model.M"));
        assertEquals("dto", nodeType(model, "com.types2.LombokDto"));
        assertEquals("other", nodeType(model, "com.types2.LombokPlain"));
    }

    @Test
    void declaredTypeAndInheritanceEdgesArePresent() throws Exception {
        Path pkg = tempDir.resolve("com/decl");
        Files.createDirectories(pkg);
        Files.writeString(pkg.resolve("Base.java"), "package com.decl; public class Base {}");
        Files.writeString(pkg.resolve("Iface.java"), "package com.decl; public interface Iface {}");
        Files.writeString(pkg.resolve("Dep.java"), "package com.decl; public class Dep { void x(){} }");
        Files.writeString(pkg.resolve("Mark.java"), """
            package com.decl;
            import java.lang.annotation.*;
            @Retention(RetentionPolicy.RUNTIME)
            @Target({ElementType.TYPE,ElementType.FIELD,ElementType.METHOD,ElementType.PARAMETER})
            public @interface Mark { Class<?> value() default Dep.class; }
            """);
        Files.writeString(pkg.resolve("Use.java"), """
            package com.decl;
            import java.util.List;
            @Mark(Dep.class)
            public class Use extends Base implements Iface {
                @Mark(Dep.class) Dep f;
                Use(Dep p) {}
                @Mark(Dep.class)
                List<Dep> m(@Mark(Dep.class) Dep p) throws RuntimeException {
                    Dep l = p;
                    for (Dep d : List.of(p)) { d.x(); }
                    try (java.io.StringReader r = new java.io.StringReader("")) { } catch (RuntimeException e) { }
                    return List.of(l);
                }
            }
            """);

        DependencyModel model = new DependencyAnalyzer(tempDir).analyze(tempDir);
        assertHas(model, "com.decl.Use", "com.decl.Base", "inheritance");
        assertHas(model, "com.decl.Use", "com.decl.Iface", "inheritance");
        assertHas(model, "com.decl.Use", "com.decl.Dep", "annotation");
        assertHas(model, "com.decl.Use", "com.decl.Dep", "type_reference");
        assertHas(model, "com.decl.Use", "com.decl.Dep", "injection");
        assertTrue(model.edges().stream().anyMatch(e -> e.sourceClass().equals("com.decl.Use") && e.targetClass().equals("com.decl.Dep")
                        && ("field_access".equals(e.dependencyType()) || "method_call".equals(e.dependencyType()) || "type_reference".equals(e.dependencyType()))),
                "expected usage edge: " + model.edges());
    }

    @Test
    void orphanedClassesAndTotalsAreConsistent() throws Exception {
        Path pkg = tempDir.resolve("com/orphan");
        Files.createDirectories(pkg);
        Files.writeString(pkg.resolve("A.java"), "package com.orphan; public class A { B b; }");
        Files.writeString(pkg.resolve("B.java"), "package com.orphan; public class B {}");
        Files.writeString(pkg.resolve("Orphan.java"), "package com.orphan; public class Orphan {}");

        DependencyModel model = new DependencyAnalyzer(tempDir).analyze(tempDir);
        assertEquals(model.nodes().size(), model.totalClasses());
        assertEquals(model.edges().size(), model.totalDependencies());
        assertTrue(model.orphanedClasses() >= 1);
        assertTrue(model.nodes().stream().anyMatch(n -> "com.orphan.Orphan".equals(n.className())));
    }

    private static void assertHas(DependencyModel model, String src, String tgt, String type) {
        assertTrue(model.edges().stream().anyMatch(e -> src.equals(e.sourceClass()) && tgt.equals(e.targetClass()) && type.equals(e.dependencyType())),
                "missing " + type + " " + src + "->" + tgt + " in " + model.edges());
    }

    private static String nodeType(DependencyModel model, String className) {
        return model.nodes().stream().filter(n -> className.equals(n.className())).map(DependencyNode::type).findFirst().orElse(null);
    }
}
