package com.backendmcp.dependency;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.*;

class DependencyAnalyzerHotspotTest {

    @Test
    void analyze_classificationTypeRefInjectionAndCycles(@TempDir Path tempDir) throws Exception {
        Path pkg = tempDir.resolve("com/example");
        Files.createDirectories(pkg.resolve("dto"));
        Files.writeString(pkg.resolve("Target.java"), """
            package com.example;
            public class Target {
                static void hit() {}
                public static String F = "f";
            }
            """);
        Files.writeString(pkg.resolve("dto/MyDto.java"), """
            package com.example.dto;
            @lombok.Data
            public class MyDto { String a; }
            """);
        Files.writeString(pkg.resolve("Repo.java"), """
            package com.example;
            @org.springframework.stereotype.Repository
            public interface Repo { }
            """);
        Files.writeString(pkg.resolve("Svc.java"), """
            package com.example;
            @org.springframework.stereotype.Service
            public class Svc {
                @org.springframework.beans.factory.annotation.Autowired
                Target f;
                Target m(Target p) throws RuntimeException {
                    Target local = p;
                    Target.hit();
                    String s = Target.F;
                    if (local instanceof Target) {}
                    Class<?> c = Target.class;
                    for (Object o : java.util.List.of()) { }
                    try (java.io.StringReader r = new java.io.StringReader("")) { } catch (RuntimeException e) { }
                    return local;
                }
            }
            """);
        Files.writeString(pkg.resolve("A.java"), "package com.example; public class A { B b; void m(){ b.m(); } }");
        Files.writeString(pkg.resolve("B.java"), "package com.example; public class B { A a; void m(){ a.m(); } }");
        Files.writeString(pkg.resolve("Self.java"), "package com.example; public class Self { Self s; void m(){ s.m(); this.m(); } }");

        DependencyAnalyzer analyzer = new DependencyAnalyzer(tempDir);
        DependencyModel model = analyzer.analyze(tempDir);

        assertThat(model.nodes()).extracting(DependencyNode::className).contains(
                "com.example.Target", "com.example.dto.MyDto", "com.example.Repo", "com.example.Svc");
        assertThat(nodeType(model, "com.example.dto.MyDto")).isEqualTo("dto");
        assertThat(nodeType(model, "com.example.Repo")).isIn("repository", "interface", "other");
        assertThat(nodeType(model, "com.example.Svc")).isIn("service", "other");
        assertThat(model.edges().stream().anyMatch(e -> e.sourceClass().equals(e.targetClass()))).isFalse();
        assertThat(model.cycles()).isNotEmpty();
        assertThat(model.edges()).anyMatch(e -> e.targetClass().equals("com.example.Target"));
    }

    @Test
    void resolveHelpers_coverNullNoiseAndCandidates() throws Exception {
        Path pkg = Files.createTempDirectory("da-hotspot-").resolve("com/h");
        Files.createDirectories(pkg);
        Files.writeString(pkg.resolve("A.java"), "package com.h; public class A {}");
        DependencyAnalyzer analyzer = new DependencyAnalyzer(pkg.getParent().getParent());
        analyzer.analyze(pkg.getParent().getParent());
        var scope = DependencyAnalyzer.class.getDeclaredMethod("resolveScopeToClass", String.class, Set.class);
        scope.setAccessible(true);
        var type = DependencyAnalyzer.class.getDeclaredMethod("resolveTypeNameToClass", String.class, Set.class, String.class);
        type.setAccessible(true);
        Set<String> names = Set.of("com.h.A", "com.other.A");

        assertThat(scope.invoke(analyzer, null, names)).isNull();
        assertThat(scope.invoke(analyzer, "", names)).isNull();
        assertThat(scope.invoke(analyzer, "  ", names)).isNull();
        assertThat(scope.invoke(analyzer, "com.h.A", names)).isEqualTo("com.h.A");
        assertThat(scope.invoke(analyzer, "x.A", names)).isIn("com.h.A", "com.other.A");

        assertThat(type.invoke(analyzer, null, names, "com.h")).isNull();
        assertThat(type.invoke(analyzer, "", names, "com.h")).isNull();
        assertThat(type.invoke(analyzer, "int", names, "com.h")).isNull();
        assertThat(type.invoke(analyzer, "String", names, "com.h")).isNull();
        assertThat(type.invoke(analyzer, "List", names, "com.h")).isNull();
        assertThat(type.invoke(analyzer, "var", names, "com.h")).isNull();
        assertThat(type.invoke(analyzer, "A", names, "com.h")).isEqualTo("com.h.A");
        assertThat(type.invoke(analyzer, "A[]", Set.of("com.h.A"), "com.x")).isEqualTo("com.h.A");
        assertThat(type.invoke(analyzer, "A", Set.of("com.h.A"), "com.x")).isEqualTo("com.h.A");
        assertThat(type.invoke(analyzer, "com.h.A", names, "com.x")).isEqualTo("com.h.A");
        assertThat(type.invoke(analyzer, "A", names, "com.nope")).isNull();
    }

    @Test
    void dedupeAndDeclaredEdges_coverGenericsAnnotationsAndCatches(@TempDir Path tempDir) throws Exception {
        Path pkg = tempDir.resolve("com/edges");
        Files.createDirectories(pkg);
        Files.writeString(pkg.resolve("Dep.java"), "package com.edges; public class Dep { void go(){} String f; }");
        Files.writeString(pkg.resolve("Ann.java"), """
            package com.edges;
            import java.lang.annotation.*;
            @Retention(RetentionPolicy.RUNTIME)
            @Target({ElementType.TYPE,ElementType.METHOD,ElementType.FIELD,ElementType.PARAMETER,ElementType.CONSTRUCTOR})
            public @interface Ann { Class<?> value() default Dep.class; }
            """);
        Files.writeString(pkg.resolve("Use.java"), """
            package com.edges;
            import java.util.*;
            @Ann(Dep.class)
            public class Use extends Dep {
                @Ann(Dep.class) Dep field;
                Use(@Ann(Dep.class) Dep p) throws RuntimeException {}
                @Ann(Dep.class)
                List<Dep> m(List<Dep> in) throws RuntimeException {
                    Dep d = in.get(0);
                    for (Dep x : in) { x.go(); String z = x.f; }
                    try (java.io.StringReader r = new java.io.StringReader("")) { } catch (RuntimeException e) { }
                    d.go(); d.go();
                    return in;
                }
            }
            """);
        DependencyAnalyzer analyzer = new DependencyAnalyzer(tempDir);
        DependencyModel model = analyzer.analyze(tempDir);
        long depEdges = model.edges().stream().filter(e -> e.sourceClass().equals("com.edges.Use") && e.targetClass().equals("com.edges.Dep")).count();
        assertThat(depEdges).isGreaterThan(0);
        assertThat(model.edges().stream().anyMatch(e -> e.sourceClass().equals("com.edges.Use") && e.targetClass().equals("com.edges.Dep") && "inheritance".equals(e.dependencyType()))).isTrue();
    }

    private static String nodeType(DependencyModel model, String className) {
        return model.nodes().stream().filter(n -> n.className().equals(className)).map(DependencyNode::type).findFirst().orElse("missing");
    }
}
