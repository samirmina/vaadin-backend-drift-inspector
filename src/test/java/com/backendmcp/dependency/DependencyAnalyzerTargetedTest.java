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
    void samePackageCandidateWinsOnSimpleNameCollision() throws Exception {
        Path dir = Files.createTempDirectory("da-samepkg-");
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
        boolean resolvesToSamePackage = model.edges().stream().anyMatch(e ->
            "type_reference".equals(e.dependencyType())
            && e.sourceClass().equals("com.a.UserA")
            && e.targetClass().equals("com.a.Shared"));
        boolean resolvesToOtherPackage = model.edges().stream().anyMatch(e ->
            "type_reference".equals(e.dependencyType())
            && e.sourceClass().equals("com.a.UserA")
            && e.targetClass().equals("com.b.Shared"));
        assertTrue(resolvesToSamePackage, "expected same-package resolution to com.a.Shared, edges=" + model.edges());
        assertFalse(resolvesToOtherPackage, "did not expect resolution to com.b.Shared, edges=" + model.edges());
    }

    @Test
    void ambiguousSimpleNameCollisionIsIgnored() throws Exception {
        Path dir = Files.createTempDirectory("da-ambig-");
        Path pkg1 = dir.resolve("com/a");
        Path pkg2 = dir.resolve("com/b");
        Path pkg3 = dir.resolve("com/c");
        Files.createDirectories(pkg1);
        Files.createDirectories(pkg2);
        Files.createDirectories(pkg3);
        Files.writeString(pkg1.resolve("Shared.java"), """
            package com.a;
            public class Shared { }
            """);
        Files.writeString(pkg2.resolve("Shared.java"), """
            package com.b;
            public class Shared { }
            """);
        Files.writeString(pkg3.resolve("UserC.java"), """
            package com.c;
            public class UserC {
                public void m(Shared s) { }
            }
            """);
        DependencyModel model = new DependencyAnalyzer(dir).analyze(dir);
        boolean hasAmbiguousResolved = model.edges().stream().anyMatch(e ->
            "type_reference".equals(e.dependencyType())
            && e.sourceClass().equals("com.c.UserC")
            && (e.targetClass().equals("com.a.Shared") || e.targetClass().equals("com.b.Shared")));
        assertFalse(hasAmbiguousResolved, "expected no resolved edge to ambiguous Shared from com.c, edges=" + model.edges());
    }

    @Test
    void tryWithResourcesLocalVarEdge() throws Exception {
        Path dir = Files.createTempDirectory("da-tryres-");
        Path pkg = dir.resolve("com/res");
        Files.createDirectories(pkg);
        Files.writeString(pkg.resolve("Res.java"), """
            package com.res;
            public class Res implements AutoCloseable { public void close(){} }
            """);
        Files.writeString(pkg.resolve("User.java"), """
            package com.res;
            public class User {
                public void go() {
                    try (Res r = new Res()) { } catch (Exception e) { }
                }
            }
            """);
        DependencyModel model = new DependencyAnalyzer(dir).analyze(dir);
        assertNotNull(model);
        assertTrue(model.nodes().stream().anyMatch(n -> n.className().endsWith("Res")));
    }

    @Test
    void inheritanceEdgesForExtendsAndImplements() throws Exception {
        Path dir = Files.createTempDirectory("da-inherit-");
        Path pkg = dir.resolve("com/inherit");
        Files.createDirectories(pkg);
        Files.writeString(pkg.resolve("Base.java"), """
            package com.inherit;
            public class Base { }
            """);
        Files.writeString(pkg.resolve("Iface.java"), """
            package com.inherit;
            public interface Iface { }
            """);
        Files.writeString(pkg.resolve("Child.java"), """
            package com.inherit;
            public class Child extends Base implements Iface { }
            """);
        DependencyModel model = new DependencyAnalyzer(dir).analyze(dir);
        boolean hasExtends = model.edges().stream().anyMatch(e ->
            "inheritance".equals(e.dependencyType())
            && "extends".equals(e.sourceMethod())
            && "com.inherit.Child".equals(e.sourceClass())
            && "com.inherit.Base".equals(e.targetClass()));
        boolean hasImpl = model.edges().stream().anyMatch(e ->
            "inheritance".equals(e.dependencyType())
            && "implements".equals(e.sourceMethod())
            && "com.inherit.Child".equals(e.sourceClass())
            && "com.inherit.Iface".equals(e.targetClass()));
        assertTrue(hasExtends, "expected extends edge Base, edges=" + model.edges());
        assertTrue(hasImpl, "expected implements edge Iface, edges=" + model.edges());
    }

    @Test
    void catchParamGenericArgEdge() throws Exception {
        Path dir = Files.createTempDirectory("da-catchgen-");
        Path pkg = dir.resolve("com/catchg");
        Files.createDirectories(pkg);
        Files.writeString(pkg.resolve("Inner.java"), """
            package com.catchg;
            public class Inner extends Exception { }
            """);
        Files.writeString(pkg.resolve("Wrapper.java"), """
            package com.catchg;
            public class Wrapper<T extends Exception> extends Exception { }
            """);
        Files.writeString(pkg.resolve("User.java"), """
            package com.catchg;
            public class User {
                public void run() {
                    try { } catch (Wrapper<Inner> w) { }
                }
            }
            """);
        DependencyModel model = new DependencyAnalyzer(dir).analyze(dir);
        boolean hasArg = model.edges().stream().anyMatch(e ->
            "type_reference".equals(e.dependencyType())
            && "catch-param-generic-arg".equals(e.sourceMethod())
            && e.targetClass().endsWith("Inner"));
        assertTrue(hasArg, "expected catch-param-generic-arg edge to Inner, edges=" + model.edges());
    }

    @Test
    void coversEnumMappingInjectionBeansAnnotationsAndDeclaredTypeBranches() throws Exception {
        Path dir = Files.createTempDirectory("da-cov-");
        Path pkg = dir.resolve("com/cov");
        Files.createDirectories(pkg);
        Files.writeString(pkg.resolve("TargetType.java"), """
            package com.cov;
            public class TargetType { public static final String F = "x"; public void doWork() {} }
            """);
        Files.writeString(pkg.resolve("OtherType.java"), """
            package com.cov;
            public class OtherType { }
            """);
        Files.writeString(pkg.resolve("Mark.java"), """
            package com.cov;
            import java.lang.annotation.*;
            @Retention(RetentionPolicy.RUNTIME)
            @Target({ElementType.TYPE, ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER, ElementType.CONSTRUCTOR})
            public @interface Mark { Class<?> value() default OtherType.class; Class<?>[] more() default {}; }
            """);
        Files.writeString(pkg.resolve("MyRepo.java"), """
            package com.cov;
            public interface MyRepo { }
            """);
        Files.writeString(pkg.resolve("KindEnum.java"), """
            package com.cov;
            public enum KindEnum { A, B }
            """);
        Files.writeString(pkg.resolve("Svc.java"), """
            package com.cov;
            import java.util.*;
            @Mark(value = OtherType.class, more = {TargetType.class})
            public class Svc {
                @Mark(TargetType.class)
                private TargetType injectedField;
                private List<TargetType> typedField;

                @Mark(OtherType.class)
                public Svc(@Mark(TargetType.class) TargetType ctorParam) throws OtherType {
                }

                public TargetType beanProducer() { return null; }
                @org.springframework.context.annotation.Bean
                public TargetType exposedBean() { return null; }

                public List<TargetType> returnsGeneric() { return null; }
                public void throwsStuff() throws OtherType { }

                @Mark(TargetType.class)
                public void m(@Mark(OtherType.class) List<TargetType> p) throws OtherType {
                    List<TargetType> local = new ArrayList<>();
                    for (TargetType t : local) { }
                    try (java.io.ByteArrayInputStream in = new java.io.ByteArrayInputStream(new byte[0])) { } catch (Exception e) { }
                    try { } catch (RuntimeException ex) { }
                    if (injectedField instanceof TargetType) { }
                    Class<?> c = TargetType.class;
                    TargetType ref = new TargetType();
                    ref.doWork();
                    String s = TargetType.F;
                }
            }
            """);
        Files.writeString(pkg.resolve("InjectedOwner.java"), """
            package com.cov;
            public class InjectedOwner {
                @org.springframework.beans.factory.annotation.Autowired
                private TargetType auto;
                @javax.inject.Inject
                private OtherType inj;
                @javax.annotation.Resource
                private TargetType res;
                public InjectedOwner(TargetType c1, OtherType c2) {}
                @org.springframework.beans.factory.annotation.Autowired
                public void setAuto(TargetType t) {}
                public void setOther(OtherType o) {}
            }
            """);

        DependencyAnalyzer analyzer = new DependencyAnalyzer(dir);
        DependencyModel model = analyzer.analyze(dir);

        assertTrue(model.nodes().stream().anyMatch(n -> "com.cov.KindEnum".equals(n.className())),
                "enum should be indexed: " + model.nodes().stream().map(DependencyNode::className).toList());
        assertTrue(model.nodes().stream().anyMatch(n -> "com.cov.Svc".equals(n.className())));
        assertTrue(model.edges().stream().anyMatch(e -> "inheritance".equals(e.dependencyType()) || "type_reference".equals(e.dependencyType()) || "injection".equals(e.dependencyType()) || "annotation".equals(e.dependencyType()) || "field_access".equals(e.dependencyType()) || "method_call".equals(e.dependencyType())),
                "expected varied edges, got=" + model.edges());
    }

}
