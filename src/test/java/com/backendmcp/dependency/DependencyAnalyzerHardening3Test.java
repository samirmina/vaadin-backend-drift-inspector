package com.backendmcp.dependency;

import com.backendmcp.config.DriftInspectorConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class DependencyAnalyzerHardening3Test {

    @TempDir
    Path tempDir;

    @Test
    void resolveTypeNameToClassCoversNoiseSamePkgAndQualified() throws Exception {
        Path pkg = tempDir.resolve("com/r3");
        Files.createDirectories(pkg);
        Files.writeString(pkg.resolve("A.java"), "package com.r3; public class A {}");
        Files.writeString(pkg.resolve("B.java"), "package com.r3; public class B {}");
        DependencyAnalyzer analyzer = new DependencyAnalyzer(tempDir);
        analyzer.analyze(tempDir);
        var m = DependencyAnalyzer.class.getDeclaredMethod("resolveTypeNameToClass", String.class, Set.class, String.class);
        m.setAccessible(true);
        Set<String> names = Set.of("com.r3.A", "com.r3.B", "com.other.A");

        assertNull(m.invoke(analyzer, "int", names, "com.r3"));
        assertNull(m.invoke(analyzer, "String", names, "com.r3"));
        assertNull(m.invoke(analyzer, "List", names, "com.r3"));
        assertNull(m.invoke(analyzer, "Optional", names, "com.r3"));
        assertNull(m.invoke(analyzer, "ResponseEntity", names, "com.r3"));
        assertNull(m.invoke(analyzer, "Logger", names, "com.r3"));
        assertNull(m.invoke(analyzer, "Object", names, "com.r3"));
        assertNull(m.invoke(analyzer, "var", names, "com.r3"));
        assertNull(m.invoke(analyzer, "void", names, "com.r3"));
        assertNull(m.invoke(analyzer, "foo", names, "com.r3"));
        assertEquals("com.r3.A", m.invoke(analyzer, "A", names, "com.r3"));
        assertEquals("com.r3.A", m.invoke(analyzer, "com.r3.A", names, "com.r3"));
        assertNull(m.invoke(analyzer, "A", names, "com.unknown"));
        assertEquals("com.r3.B", m.invoke(analyzer, "B[]", names, "com.r3"));
        assertNull(m.invoke(analyzer, "java.lang.Unknown", names, "com.r3"));
        assertNull(m.invoke(analyzer, "A.class", names, "com.r3"));
    }

    @Test
    void classifyClassCoversAnnotationsDtoAndFallbacks() throws Exception {
        Path pkg = tempDir.resolve("com/c3");
        Files.createDirectories(pkg.resolve("dto"));
        Files.createDirectories(pkg.resolve("dtos"));
        Files.createDirectories(pkg.resolve("model"));
        Files.writeString(pkg.resolve("Ctl.java"), "package com.c3; @RestController class Ctl {}");
        Files.writeString(pkg.resolve("Svc.java"), "package com.c3; @Service class Svc {}");
        Files.writeString(pkg.resolve("Repo.java"), "package com.c3; @Repository interface Repo {}");
        Files.writeString(pkg.resolve("Ent.java"), "package com.c3; @Entity class Ent {}");
        Files.writeString(pkg.resolve("Conf.java"), "package com.c3; @Configuration class Conf {}");
        Files.writeString(pkg.resolve("Comp.java"), "package com.c3; @Component class Comp {}");
        Files.writeString(pkg.resolve("Req.java"), "package com.c3; class MyRequest {}");
        Files.writeString(pkg.resolve("Res.java"), "package com.c3; class MyResponse {}");
        Files.writeString(pkg.resolve("Cmd.java"), "package com.c3; class MyCommand {}");
        Files.writeString(pkg.resolve("Qry.java"), "package com.c3; class MyQuery {}");
        Files.writeString(pkg.resolve("Payload.java"), "package com.c3; class MyPayload {}");
        Files.writeString(pkg.resolve("Vo.java"), "package com.c3; class MyVo {}");
        Files.writeString(pkg.resolve("Result.java"), "package com.c3; class MyResult {}");
        Files.writeString(pkg.resolve("Model.java"), "package com.c3; class SomeModel {}");
        Files.writeString(pkg.resolve("dto/D1.java"), "package com.c3.dto; class D1 {}");
        Files.writeString(pkg.resolve("dtos/D2.java"), "package com.c3.dtos; class D2 {}");
        Files.writeString(pkg.resolve("model/M1.java"), "package com.c3.model; class M1 {}");
        Files.writeString(pkg.resolve("LombokDataDto.java"), "package com.c3; @lombok.Data class LombokDataDto {}");
        Files.writeString(pkg.resolve("LombokDataPlain.java"), "package com.c3; @lombok.Data class LombokDataPlain {}");
        Files.writeString(pkg.resolve("IFace.java"), "package com.c3; interface IFace {}");
        Files.writeString(pkg.resolve("Other.java"), "package com.c3; class Other {}");

        DependencyModel model = new DependencyAnalyzer(tempDir).analyze(tempDir);
        assertEquals("controller", type(model,"com.c3.Ctl"));
        assertEquals("service", type(model,"com.c3.Svc"));
        assertEquals("interface", type(model,"com.c3.Repo"));
        assertEquals("entity", type(model,"com.c3.Ent"));
        assertEquals("service", type(model,"com.c3.Conf"));
        assertEquals("service", type(model,"com.c3.Comp"));
        assertEquals("dto", type(model,"com.c3.MyRequest"));
        assertEquals("dto", type(model,"com.c3.MyResponse"));
        assertEquals("dto", type(model,"com.c3.MyCommand"));
        assertEquals("dto", type(model,"com.c3.MyQuery"));
        assertEquals("dto", type(model,"com.c3.MyPayload"));
        assertEquals("dto", type(model,"com.c3.MyVo"));
        assertEquals("dto", type(model,"com.c3.MyResult"));
        assertEquals("dto", type(model,"com.c3.SomeModel"));
        assertEquals("dto", type(model,"com.c3.dto.D1"));
        assertEquals("dto", type(model,"com.c3.dtos.D2"));
        assertEquals("dto", type(model,"com.c3.model.M1"));
        assertEquals("dto", type(model,"com.c3.LombokDataDto"));
        assertEquals("other", type(model,"com.c3.LombokDataPlain"));
        assertEquals("interface", type(model,"com.c3.IFace"));
        assertEquals("other", type(model,"com.c3.Other"));
    }

    @Test
    void resolveScopeToClassHandlesGenericsArraysAndSimple() throws Exception {
        Path pkg = tempDir.resolve("com/s3");
        Files.createDirectories(pkg);
        Files.writeString(pkg.resolve("A.java"), "package com.s3; public class A {}");
        DependencyAnalyzer analyzer = new DependencyAnalyzer(tempDir);
        analyzer.analyze(tempDir);
        var m = DependencyAnalyzer.class.getDeclaredMethod("resolveScopeToClass", String.class, Set.class);
        m.setAccessible(true);
        Set<String> names = Set.of("com.s3.A");
        assertEquals("com.s3.A", m.invoke(analyzer, "A", names));
        assertEquals("com.s3.A", m.invoke(analyzer, "com.s3.A", names));
        assertEquals("com.s3.A", m.invoke(analyzer, "A[]", names));
        assertNull(m.invoke(analyzer, "Unknown", names));
        assertNull(m.invoke(analyzer, null, names));
        assertNull(m.invoke(analyzer, "", names));
    }

    @Test
    void injectionBeanAndDeclaredEdgesDetected() throws Exception {
        Path pkg = tempDir.resolve("com/e3");
        Files.createDirectories(pkg);
        Files.writeString(pkg.resolve("Dep.java"), "package com.e3; public class Dep {}");
        Files.writeString(pkg.resolve("Other.java"), "package com.e3; public class Other {}");
        Files.writeString(pkg.resolve("Cfg.java"), """
            package com.e3;
            import org.springframework.context.annotation.Bean;
            public class Cfg { @Bean Dep dep(){ return new Dep(); } }
            """);
        Files.writeString(pkg.resolve("Use.java"), """
            package com.e3;
            import org.springframework.beans.factory.annotation.Autowired;
            import javax.inject.Inject;
            import jakarta.annotation.Resource;
            public class Use {
                @Autowired Dep d1;
                @Inject Dep d2;
                @Resource Dep d3;
                Use(Dep p) {}
                @Autowired void setDep(Dep d) {}
                void setOther(Other o) {}
            }
            """);
        DependencyModel model = new DependencyAnalyzer(tempDir).analyze(tempDir);
        assertHas(model, "com.e3.Cfg", "com.e3.Dep", "type_reference");
        assertHas(model, "com.e3.Use", "com.e3.Dep", "injection");
        assertHas(model, "com.e3.Use", "com.e3.Dep", "type_reference");
        assertTrue(model.edges().stream().anyMatch(e -> e.sourceClass().equals("com.e3.Use") && e.targetClass().equals("com.e3.Other")), "edges="+model.edges());
    }

    private static String type(DependencyModel model, String cn) {
        return model.nodes().stream().filter(n -> cn.equals(n.className())).map(DependencyNode::type).findFirst().orElse(null);
    }
    private static void assertHas(DependencyModel model, String src, String tgt, String type) {
        assertTrue(model.edges().stream().anyMatch(e -> src.equals(e.sourceClass()) && tgt.equals(e.targetClass()) && type.equals(e.dependencyType())),
                "missing " + type + " " + src + "->" + tgt);
    }
}
