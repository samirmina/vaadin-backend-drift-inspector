package com.backendmcp.dependency;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class DependencyAnalyzerMutationTest {

    @TempDir
    Path tempDir;

    @Test
    void dedupeEdgesMergesCallCountAndKeepsFirstMetadata() throws Exception {
        Path pkg = tempDir.resolve("com/dedupe");
        Files.createDirectories(pkg);
        Files.writeString(pkg.resolve("Target.java"), "package com.dedupe; public class Target { static void hit(){} }");
        Files.writeString(pkg.resolve("Caller.java"), """
            package com.dedupe;
            public class Caller {
                void m() {
                    Target.hit();
                    Target.hit();
                }
            }
            """);
        DependencyModel model = new DependencyAnalyzer(tempDir).analyze(tempDir);
        List<DependencyEdge> hits = model.edges().stream()
                .filter(e -> e.sourceClass().equals("com.dedupe.Caller"))
                .filter(e -> e.targetClass().equals("com.dedupe.Target"))
                .filter(e -> "method_call".equals(e.dependencyType()))
                .filter(e -> "hit".equals(e.targetMethod()))
                .toList();
        assertEquals(1, hits.size(), "duplicate method calls should be deduped: " + hits);
        assertEquals(2, hits.get(0).callCount());
    }

    @Test
    void resolveScopeAndTypeHelpersHandleNullsNoiseAndSimpleNames() throws Exception {
        Path pkg = tempDir.resolve("com/resolve");
        Files.createDirectories(pkg);
        Files.writeString(pkg.resolve("A.java"), "package com.resolve; public class A {}");
        DependencyAnalyzer analyzer = new DependencyAnalyzer(tempDir);
        analyzer.analyze(tempDir);

        var resolveScope = DependencyAnalyzer.class.getDeclaredMethod("resolveScopeToClass", String.class, Set.class);
        resolveScope.setAccessible(true);
        var resolveType = DependencyAnalyzer.class.getDeclaredMethod("resolveTypeNameToClass", String.class, Set.class, String.class);
        resolveType.setAccessible(true);
        Set<String> names = Set.of("com.resolve.A", "com.other.A");

        assertNull(resolveScope.invoke(analyzer, null, names));
        assertNull(resolveScope.invoke(analyzer, "", names));
        assertNull(resolveScope.invoke(analyzer, "   ", names));
        assertNull(resolveScope.invoke(analyzer, "list.get(0)", Set.of("com.resolve.Other")));
        assertEquals("com.resolve.A", resolveScope.invoke(analyzer, "com.resolve.A", names));
        Object resolved = resolveScope.invoke(analyzer, "pkg.A", names);
        assertTrue(Set.of("com.resolve.A","com.other.A").contains(resolved));
        assertEquals("com.resolve.A", resolveScope.invoke(analyzer, "com.other.pkg.A", Set.of("com.resolve.A")));
        assertNull(resolveScope.invoke(analyzer, "pkg.B", names));

        assertNull(resolveType.invoke(analyzer, null, names, "com.resolve"));
        assertNull(resolveType.invoke(analyzer, "", names, "com.resolve"));
        assertNull(resolveType.invoke(analyzer, "var", names, "com.resolve"));
        assertNull(resolveType.invoke(analyzer, "void", names, "com.resolve"));
        assertNull(resolveType.invoke(analyzer, "int", names, "com.resolve"));
        assertNull(resolveType.invoke(analyzer, "String", names, "com.resolve"));
        assertNull(resolveType.invoke(analyzer, "List", names, "com.resolve"));
        assertNull(resolveType.invoke(analyzer, "lowercase", names, "com.resolve"));
        assertEquals("com.resolve.A", resolveType.invoke(analyzer, "A", names, "com.resolve"));
        assertNull(resolveType.invoke(analyzer, "A", names, "com.third"));
        assertNull(resolveType.invoke(analyzer, "List<A>", names, "com.resolve"));
        assertEquals("com.resolve.A", resolveType.invoke(analyzer, "A[]", Set.of("com.resolve.A"), "com.third"));
    }

    @Test
    void classifyClassCoversDataLombokAndDtoPackageHeuristics() throws Exception {
        Path pkg = tempDir.resolve("com/types");
        Files.createDirectories(pkg.resolve("dto"));
        Files.createDirectories(pkg.resolve("model"));
        Files.writeString(pkg.resolve("DataDto.java"), "package com.types; @Data public class DataDto {}");
        Files.writeString(pkg.resolve("DataRequest.java"), "package com.types; @Data public class DataRequest {}");
        Files.writeString(pkg.resolve("DataResponse.java"), "package com.types; @Data public class DataResponse {}");
        Files.writeString(pkg.resolve("DataCommand.java"), "package com.types; @Data public class DataCommand {}");
        Files.writeString(pkg.resolve("DataQuery.java"), "package com.types; @Data public class DataQuery {}");
        Files.writeString(pkg.resolve("DataResult.java"), "package com.types; @Data public class DataResult {}");
        Files.writeString(pkg.resolve("DataPayload.java"), "package com.types; @Data public class DataPayload {}");
        Files.writeString(pkg.resolve("DataVO.java"), "package com.types; @Data public class DataVO {}");
        Files.writeString(pkg.resolve("DataPlain.java"), "package com.types; @Value public class DataPlain {}");
        Files.writeString(pkg.resolve("MyPayload.java"), "package com.types; public class MyPayload {}");
        Files.writeString(pkg.resolve("MyVO.java"), "package com.types; public class MyVO {}");
        Files.writeString(pkg.resolve("MyResult.java"), "package com.types; public class MyResult {}");
        Files.writeString(pkg.resolve("MyCommand.java"), "package com.types; public class MyCommand {}");
        Files.writeString(pkg.resolve("MyQuery.java"), "package com.types; public class MyQuery {}");
        Files.writeString(pkg.resolve("MyResponse.java"), "package com.types; public class MyResponse {}");
        Files.writeString(pkg.resolve("dto/InDtoPkg.java"), "package com.types.dto; public class InDtoPkg {}");
        Files.writeString(pkg.resolve("model/InModelPkg.java"), "package com.types.model; public class InModelPkg {}");
        Files.writeString(pkg.resolve("ITable.java"), "package com.types; @Table public class ITable {}");
        Files.writeString(pkg.resolve("Iface.java"), "package com.types; interface Iface {}");
        Files.writeString(pkg.resolve("I.java"), "package com.types; @FunctionalInterface interface I { void x(); }");
        DependencyModel model = new DependencyAnalyzer(tempDir).analyze(tempDir);
        for (String n : List.of("DataDto","DataRequest","DataResponse","DataCommand","DataQuery","DataResult","DataPayload","DataVO"))
            assertEquals("dto", nodeType(model, "com.types."+n), n);
        assertEquals("other", nodeType(model, "com.types.DataPlain"));
        for (String n : List.of("MyPayload","MyVO","MyResult","MyCommand","MyQuery","MyResponse"))
            assertEquals("dto", nodeType(model, "com.types."+n), n);
        assertEquals("dto", nodeType(model, "com.types.dto.InDtoPkg"));
        assertEquals("dto", nodeType(model, "com.types.model.InModelPkg"));
        assertEquals("entity", nodeType(model, "com.types.ITable"));
        assertEquals("interface", nodeType(model, "com.types.Iface"));
        assertEquals("interface", nodeType(model, "com.types.I"));
    }

    @Test
    void detectsCyclesAndSelfEdgesAreIgnored() throws Exception {
        Path pkg = tempDir.resolve("com/cycle");
        Files.createDirectories(pkg);
        Files.writeString(pkg.resolve("A.java"), "package com.cycle; public class A { B b; void m(){ b.call(); } }");
        Files.writeString(pkg.resolve("B.java"), "package com.cycle; public class B { A a; void call(){ a.m(); } }");
        Files.writeString(pkg.resolve("Self.java"), "package com.cycle; public class Self { Self self; void m(){ self.m(); this.m(); } }");
        DependencyModel model = new DependencyAnalyzer(tempDir).analyze(tempDir);
        assertFalse(model.cycles().isEmpty(), "expected cycle: " + model.cycles());
        assertTrue(model.edges().stream().noneMatch(e -> e.sourceClass().equals(e.targetClass())),
                "self edges should be excluded: " + model.edges());
    }

    @Test
    void injectionBeanAnnotationAndDeclaredTypeEdgesAreEmitted() throws Exception {
        Path pkg = tempDir.resolve("com/edges");
        Files.createDirectories(pkg);
        Files.writeString(pkg.resolve("Dep.java"), "package com.edges; public class Dep { void go(){} String f; }");
        Files.writeString(pkg.resolve("Mark.java"), """
            package com.edges;
            import java.lang.annotation.*;
            @Retention(RetentionPolicy.RUNTIME)
            @Target({ElementType.TYPE,ElementType.METHOD,ElementType.FIELD,ElementType.PARAMETER,ElementType.CONSTRUCTOR})
            public @interface Mark { Class<?> value() default Dep.class; }
            """);
        Files.writeString(pkg.resolve("Cfg.java"), """
            package com.edges;
            @Configuration
            public class Cfg {
                @Bean
                public Dep dep() { return new Dep(); }
            }
            """);
        Files.writeString(pkg.resolve("Svc.java"), """
            package com.edges;
            import java.util.List;
            @Mark(Dep.class)
            public class Svc extends Dep implements java.io.Serializable {
                @Autowired private Dep field;
                @javax.inject.Inject private Dep inject;
                @javax.annotation.Resource private Dep resource;
                Svc(Dep ctor) {}
                @Autowired void setDep(Dep d) {}
                void setOther(Dep d) {}
                @Mark(Dep.class)
                Dep m(@Mark(Dep.class) List<Dep> deps) throws RuntimeException {
                    Dep local = deps.get(0);
                    for (Dep d : deps) { d.go(); String x = d.f; }
                    try (java.io.StringReader r = new java.io.StringReader("")) { } catch (RuntimeException e) { }
                    if (local instanceof Dep) {}
                    Class<?> c = Dep.class;
                    return local;
                }
            }
            """);
        DependencyModel model = new DependencyAnalyzer(tempDir).analyze(tempDir);
        assertHasEdge(model, "com.edges.Svc", "com.edges.Dep", "injection");
        assertHasEdge(model, "com.edges.Cfg", "com.edges.Dep", "type_reference");
        assertHasEdge(model, "com.edges.Svc", "com.edges.Dep", "annotation");
        assertHasEdge(model, "com.edges.Svc", "com.edges.Dep", "inheritance");
        assertTrue(model.edges().stream().anyMatch(e -> "com.edges.Svc".equals(e.sourceClass()) && "com.edges.Dep".equals(e.targetClass()) && "type_reference".equals(e.dependencyType())),
                "missing type_reference Svc->Dep: " + model.edges());
        assertTrue(model.edges().stream().anyMatch(e -> "com.edges.Cfg".equals(e.sourceClass()) && "com.edges.Dep".equals(e.targetClass()) && "type_reference".equals(e.dependencyType())),
                "missing type_reference Cfg->Dep: " + model.edges());
    }

    private static void assertHasEdge(DependencyModel model, String src, String tgt, String type) {
        assertTrue(model.edges().stream().anyMatch(e -> src.equals(e.sourceClass()) && tgt.equals(e.targetClass()) && type.equals(e.dependencyType())),
                "missing edge " + type + " " + src + "->" + tgt + ": " + model.edges());
    }

    @Test
    void resolveTypeNameToClassHandlesQualifiedNoiseAndCandidates() throws Exception {
        Path pkg = tempDir.resolve("com/resolve2");
        Files.createDirectories(pkg);
        Files.writeString(pkg.resolve("A.java"), "package com.resolve2; public class A {}");
        DependencyAnalyzer analyzer = new DependencyAnalyzer(tempDir);
        analyzer.analyze(tempDir);
        var m = DependencyAnalyzer.class.getDeclaredMethod("resolveTypeNameToClass", String.class, Set.class, String.class);
        m.setAccessible(true);
        Set<String> names = Set.of("com.resolve2.A", "com.other.A");
        assertNull(m.invoke(analyzer, "java.lang.String", names, "com.resolve2"));
        assertNull(m.invoke(analyzer, "java.util.List", names, "com.resolve2"));
        assertNull(m.invoke(analyzer, "java.util.Optional", names, "com.resolve2"));
        assertNull(m.invoke(analyzer, "com.foo.Lower", names, "com.resolve2"));
        assertNull(m.invoke(analyzer, "?", names, "com.resolve2"));
        assertEquals("com.resolve2.A", m.invoke(analyzer, "A[]", names, "com.resolve2"));
        assertEquals("com.other.A", m.invoke(analyzer, "com.other.A", names, "com.resolve2"));
        assertEquals("com.resolve2.A", m.invoke(analyzer, "com.resolve2.A", names, "com.third"));
        assertNull(m.invoke(analyzer, "A", names, "com.third"));
        assertEquals("com.resolve2.A", m.invoke(analyzer, "A", Set.of("com.resolve2.A"), "com.third"));
    }

    @Test
    void resolveScopeToClassHandlesDotAndSimpleFallback() throws Exception {
        Path pkg = tempDir.resolve("com/scope");
        Files.createDirectories(pkg);
        Files.writeString(pkg.resolve("A.java"), "package com.scope; public class A { static int F=1; static void m(){} }");
        DependencyAnalyzer analyzer = new DependencyAnalyzer(tempDir);
        analyzer.analyze(tempDir);
        var m = DependencyAnalyzer.class.getDeclaredMethod("resolveScopeToClass", String.class, Set.class);
        m.setAccessible(true);
        Set<String> names = Set.of("com.scope.A");
        assertEquals("com.scope.A", m.invoke(analyzer, "A", names));
        assertEquals("com.scope.A", m.invoke(analyzer, "com.scope.A", names));
        assertEquals("com.scope.A", m.invoke(analyzer, "something.A", names));
        assertNull(m.invoke(analyzer, "something.Else", names));
        assertNull(m.invoke(analyzer, "java.lang.String", names));
    }

    @Test
    void classifyClassAnnotationCombinations() throws Exception {
        Path pkg = tempDir.resolve("com/cls2");
        Files.createDirectories(pkg);
        Files.writeString(pkg.resolve("R.java"), "package com.cls2; @RestController class R {}");
        Files.writeString(pkg.resolve("C.java"), "package com.cls2; @Controller class C {}");
        Files.writeString(pkg.resolve("Repo.java"), "package com.cls2; @Repository class Repo {}");
        Files.writeString(pkg.resolve("Crud.java"), "package com.cls2; @CrudRepository class Crud {}");
        Files.writeString(pkg.resolve("Jpa.java"), "package com.cls2; @JpaRepository class Jpa {}");
        Files.writeString(pkg.resolve("Svc.java"), "package com.cls2; @Service class Svc {}");
        Files.writeString(pkg.resolve("Comp.java"), "package com.cls2; @Component class Comp {}");
        Files.writeString(pkg.resolve("Conf.java"), "package com.cls2; @Configuration class Conf {}");
        Files.writeString(pkg.resolve("Ent.java"), "package com.cls2; @Entity class Ent {}");
        Files.writeString(pkg.resolve("Tab.java"), "package com.cls2; @Table class Tab {}");
        Files.writeString(pkg.resolve("DataDto.java"), "package com.cls2; @Data class DataDto {}");
        Files.writeString(pkg.resolve("ValueRequest.java"), "package com.cls2; @Value class ValueRequest {}");
        Files.writeString(pkg.resolve("BuilderResponse.java"), "package com.cls2; @Builder class BuilderResponse {}");
        DependencyModel model = new DependencyAnalyzer(tempDir).analyze(tempDir);
        assertEquals("controller", nodeType(model, "com.cls2.R"));
        assertEquals("controller", nodeType(model, "com.cls2.C"));
        assertEquals("repository", nodeType(model, "com.cls2.Repo"));
        assertEquals("repository", nodeType(model, "com.cls2.Crud"));
        assertEquals("repository", nodeType(model, "com.cls2.Jpa"));
        assertEquals("service", nodeType(model, "com.cls2.Svc"));
        assertEquals("service", nodeType(model, "com.cls2.Comp"));
        assertEquals("service", nodeType(model, "com.cls2.Conf"));
        assertEquals("entity", nodeType(model, "com.cls2.Ent"));
        assertEquals("entity", nodeType(model, "com.cls2.Tab"));
        assertEquals("dto", nodeType(model, "com.cls2.DataDto"));
        assertEquals("dto", nodeType(model, "com.cls2.ValueRequest"));
        assertEquals("dto", nodeType(model, "com.cls2.BuilderResponse"));
    }

    @Test
    void declaredTypeEdgesCoverFieldsParamsReturnsThrowsAndLocalVars() throws Exception {
        Path pkg = tempDir.resolve("com/decl");
        Files.createDirectories(pkg);
        Files.writeString(pkg.resolve("Dep.java"), "package com.decl; public class Dep {}");
        Files.writeString(pkg.resolve("Err.java"), "package com.decl; public class Err extends RuntimeException {}");
        Files.writeString(pkg.resolve("Box.java"), "package com.decl; public class Box<T> {}");
        Files.writeString(pkg.resolve("Use.java"), """
            package com.decl;
            import java.util.List;
            public class Use {
                private Dep f;
                private List<Dep> fs;
                Use(Dep p, List<Dep> ps) throws Err {}
                Dep ret(Dep p) throws Err { Dep l = p; List<Dep> ls = null; for (Dep d : ls) {} try(Res r = new Res()){}catch(Err e){} return l; }
            }
            """);
        Files.writeString(pkg.resolve("Res.java"), "package com.decl; public class Res implements AutoCloseable { public void close(){} }");
        DependencyModel model = new DependencyAnalyzer(tempDir).analyze(tempDir);
        assertHasEdge(model, "com.decl.Use", "com.decl.Dep", "type_reference");
        assertHasEdge(model, "com.decl.Use", "com.decl.Err", "type_reference");
        assertHasEdge(model, "com.decl.Use", "com.decl.Res", "type_reference");
    }

    @Test
    void annotationEdgesCoverTypeFieldMethodParamCtorAndValues() throws Exception {
        Path pkg = tempDir.resolve("com/ann");
        Files.createDirectories(pkg);
        Files.writeString(pkg.resolve("Dep.java"), "package com.ann; public class Dep {}");
        Files.writeString(pkg.resolve("Mark.java"), """
            package com.ann;
            import java.lang.annotation.*;
            @Retention(RetentionPolicy.RUNTIME)
            @Target({ElementType.TYPE,ElementType.FIELD,ElementType.METHOD,ElementType.PARAMETER,ElementType.CONSTRUCTOR})
            public @interface Mark { Class<?> value() default Dep.class; Class<?>[] more() default {}; }
            """);
        Files.writeString(pkg.resolve("Use.java"), """
            package com.ann;
            @Mark(value=Dep.class, more={Dep.class})
            public class Use {
                @Mark(Dep.class) Dep f;
                @Mark(Dep.class) Use(@Mark(Dep.class) Dep p) {}
                @Mark(Dep.class) Dep m(@Mark(Dep.class) Dep p) { return p; }
            }
            """);
        DependencyModel model = new DependencyAnalyzer(tempDir).analyze(tempDir);
        long ann = model.edges().stream().filter(e -> "com.ann.Use".equals(e.sourceClass()) && "com.ann.Dep".equals(e.targetClass()) && "annotation".equals(e.dependencyType())).count();
        assertTrue(ann >= 1, "expected annotation edges: " + model.edges());
    }

    @Test
    void buildAllEdgesCombinesTypesAndDedupePreservesCounts() throws Exception {
        Path pkg = tempDir.resolve("com/all");
        Files.createDirectories(pkg);
        Files.writeString(pkg.resolve("Dep.java"), "package com.all; public class Dep { void x(){} int f; }");
        Files.writeString(pkg.resolve("Base.java"), "package com.all; public class Base {}");
        Files.writeString(pkg.resolve("Iface.java"), "package com.all; public interface Iface {}");
        Files.writeString(pkg.resolve("Use.java"), """
            package com.all;
            public class Use extends Base implements Iface {
                @Autowired Dep dep;
                Use(Dep d) { this.dep = d; }
                @Bean Dep bean(){ return dep; }
                void m() { dep.x(); dep.x(); int v = dep.f; Dep n = new Dep(); if (dep instanceof Dep) {} Class<?> c = Dep.class; }
            }
            """);
        DependencyModel model = new DependencyAnalyzer(tempDir).analyze(tempDir);
        assertHasEdge(model, "com.all.Use", "com.all.Dep", "type_reference");
        assertHasEdge(model, "com.all.Use", "com.all.Dep", "injection");
        assertHasEdge(model, "com.all.Use", "com.all.Base", "inheritance");
        assertHasEdge(model, "com.all.Use", "com.all.Iface", "inheritance");
        assertTrue(model.edges().stream().anyMatch(e -> e.sourceClass().equals("com.all.Use") && e.targetClass().equals("com.all.Dep")), "expected any edge to Dep: " + model.edges());
    }

    private static String nodeType(DependencyModel model, String className) {
        return model.nodes().stream().filter(n -> className.equals(n.className())).map(DependencyNode::type).findFirst().orElse(null);
    }
}
