package com.backendmcp.dependency;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DependencyAnalyzerHardening4Test {

    @TempDir
    Path tempDir;

    private void write(Path root, String rel, String content) throws Exception {
        Path p = root.resolve(rel);
        Files.createDirectories(p.getParent());
        Files.writeString(p, content);
    }

    @Test
    void classifyClassCoversDtoLombokAndInterfaceNoise() throws Exception {
        Path root = tempDir.resolve("p1");
        Files.createDirectories(root);
        write(root, "com/a/UserDto.java", "package com.a; @lombok.Data public class UserDto { private String name; }");
        write(root, "com/a/UserRequest.java", "package com.a; public class UserRequest {}");
        write(root, "com/a/SaveCommand.java", "package com.a; public class SaveCommand {}");
        write(root, "com/a/MyModel.java", "package com.a; public class MyModel {}");
        write(root, "com/a/model/InnerPayload.java", "package com.a.model; public class InnerPayload {}");
        write(root, "com/a/IThing.java", "package com.a; @FunctionalInterface public interface IThing { void run(); }");
        write(root, "com/a/PlainThing.java", "package com.a; public class PlainThing {}");

        DependencyModel model = new DependencyAnalyzer(root).analyze(List.of(root));
        assertEquals("dto", model.nodes().stream().filter(n->n.className().endsWith("UserDto")).findFirst().orElseThrow().type());
        assertEquals("dto", model.nodes().stream().filter(n->n.className().endsWith("UserRequest")).findFirst().orElseThrow().type());
        assertEquals("dto", model.nodes().stream().filter(n->n.className().endsWith("SaveCommand")).findFirst().orElseThrow().type());
        assertEquals("dto", model.nodes().stream().filter(n->n.className().endsWith("MyModel")).findFirst().orElseThrow().type());
        assertEquals("dto", model.nodes().stream().filter(n->n.className().endsWith("InnerPayload")).findFirst().orElseThrow().type());
        assertEquals("interface", model.nodes().stream().filter(n->n.className().endsWith("IThing")).findFirst().orElseThrow().type());
        assertEquals("other", model.nodes().stream().filter(n->n.className().endsWith("PlainThing")).findFirst().orElseThrow().type());
    }

    @Test
    void resolveTypeNameToClassHandlesSamePackageAndNoise() throws Exception {
        Path root = tempDir.resolve("p2");
        Files.createDirectories(root);
        // two Foo classes in different packages; source in com.a should resolve to com.a.Foo
        write(root, "com/a/Foo.java", "package com.a; public class Foo {}");
        write(root, "com/b/Foo.java", "package com.b; public class Foo {}");
        write(root, "com/a/Bar.java", "package com.a; public class Bar {}");
        write(root, "com/a/Use.java", """
            package com.a;
            import java.util.List;
            public class Use {
                private Foo foo;
                private List<Bar> bars;
                private String name;
                private int count;
                void m(Object o) {
                    if (o instanceof Bar b) { }
                }
            }
            """);

        DependencyModel model = new DependencyAnalyzer(root).analyze(List.of(root));
        boolean hasAFoo = model.edges().stream().anyMatch(e -> e.sourceClass().equals("com.a.Use") && e.targetClass().equals("com.a.Foo"));
        boolean hasBFoo = model.edges().stream().anyMatch(e -> e.sourceClass().equals("com.a.Use") && e.targetClass().equals("com.b.Foo"));
        boolean hasBar = model.edges().stream().anyMatch(e -> e.sourceClass().equals("com.a.Use") && e.targetClass().equals("com.a.Bar"));
        boolean hasStringNoise = model.edges().stream().anyMatch(e -> e.targetClass().endsWith("String"));
        assertTrue(hasAFoo, "expected edge to same-package Foo: " + model.edges());
        assertFalse(hasBFoo, "must not resolve to other-package Foo: " + model.edges());
        assertTrue(hasBar, "expected edge to Bar: " + model.edges());
        assertFalse(hasStringNoise, "primitive/String must be ignored: " + model.edges());
    }

    @Test
    void resolveTypeNameToClassIgnoresLowercaseAndQualifiedNoise() throws Exception {
        Path root = tempDir.resolve("p3");
        Files.createDirectories(root);
        write(root, "com/a/Target.java", "package com.a; public class Target {}");
        write(root, "com/a/Use2.java", """
            package com.a;
            import java.util.Optional;
            public class Use2 {
                private Optional<Target> target;
                private java.lang.Integer n;
                void m() { Target t = new Target(); }
            }
            """);
        DependencyModel model = new DependencyAnalyzer(root).analyze(List.of(root));
        assertTrue(model.edges().stream().anyMatch(e -> e.sourceClass().equals("com.a.Use2") && e.targetClass().equals("com.a.Target")));
        assertFalse(model.edges().stream().anyMatch(e -> e.targetClass().contains("Integer") || e.targetClass().equals("java.lang.Integer")));
    }
}
