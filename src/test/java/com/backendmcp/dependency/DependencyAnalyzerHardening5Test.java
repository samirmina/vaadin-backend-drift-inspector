package com.backendmcp.dependency;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DependencyAnalyzerHardening5Test {

    @TempDir
    Path tempDir;

    private void write(Path root, String rel, String content) throws Exception {
        Path p = root.resolve(rel);
        Files.createDirectories(p.getParent());
        Files.writeString(p, content);
    }

    @Test
    void tryWithResourcesAndAnnotationContextsProduceEdges() throws Exception {
        Path root = tempDir.resolve("p5");
        Files.createDirectories(root);
        write(root, "com/a/MyRes.java", "package com.a; public class MyRes implements AutoCloseable { public void close(){} }");
        write(root, "com/a/Inner.java", "package com.a; public class Inner {}");
        write(root, "com/a/Mark.java", "package com.a; public @interface Mark { Class<?> value() default Object.class; }");
        write(root, "com/a/E.java", """
            package com.a;
            @Mark(MyRes.class)
            public enum E { A }
            """);
        write(root, "com/a/Use.java", """
            package com.a;
            import java.util.List;
            public class Use {
                @Mark(MyRes.class)
                private MyRes field;
                public Use(@Mark(MyRes.class) MyRes p) {}
                @Mark(MyRes.class)
                void m() throws Exception {
                    try (MyRes r = new MyRes()) { }
                    try (List<MyRes> rs = null) { }
                }
            }
            """);
        DependencyModel model = new DependencyAnalyzer(root).analyze(List.of(root));
        List<DependencyEdge> edges = model.edges().stream().filter(e -> e.sourceClass().equals("com.a.Use")).toList();
        assertTrue(edges.stream().anyMatch(e -> e.targetClass().equals("com.a.MyRes") && "annotation-value-class".equals(e.sourceMethod())), "edges="+edges);
        assertTrue(edges.stream().anyMatch(e -> e.targetClass().equals("com.a.MyRes") && "local-var-type".equals(e.sourceMethod())), "edges="+edges);
        assertTrue(edges.stream().anyMatch(e -> e.targetClass().equals("com.a.MyRes") && "local-var-type-generic-arg".equals(e.sourceMethod())), "edges="+edges);
        assertTrue(edges.stream().anyMatch(e -> e.targetClass().equals("com.a.MyRes") && "field-type".equals(e.sourceMethod())), "edges="+edges);

        List<DependencyEdge> enumEdges = model.edges().stream().filter(e -> e.sourceClass().equals("com.a.E")).toList();
        assertTrue(enumEdges.stream().anyMatch(e -> e.targetClass().equals("com.a.MyRes")), "enumEdges="+enumEdges);
    }
}
