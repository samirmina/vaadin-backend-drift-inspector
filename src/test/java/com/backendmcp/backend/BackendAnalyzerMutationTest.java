package com.backendmcp.backend;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.type.ClassOrInterfaceType;
import com.github.javaparser.symbolsolver.resolution.typesolvers.CombinedTypeSolver;
import com.github.javaparser.symbolsolver.resolution.typesolvers.ReflectionTypeSolver;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import static org.assertj.core.api.Assertions.*;

class BackendAnalyzerMutationTest {

    @Test
    void analyze_controllerMappings_securityAndParams(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("SecuredController.java"), """
            package com.example;
            import org.springframework.web.bind.annotation.*;
            import org.springframework.security.access.prepost.*;
            import javax.annotation.security.*;
            import java.util.List;

            @RestController
            @RequestMapping("/api")
            public class SecuredController {
                @GetMapping("/a")
                @PreAuthorize("hasRole('ADMIN')")
                @PostAuthorize("returnObject != null")
                @Secured({"ROLE_ADMIN", "ROLE_USER"})
                @RolesAllowed({"ADMIN", "USER"})
                public String a(@RequestParam String q, @PathVariable("id") Long id) { return svc.call(q); }

                @RequestMapping(value = "/b", method = RequestMethod.POST)
                public String b() { return "b"; }

                @PostMapping
                public String root() { return "root"; }

                @PutMapping("/c")
                public List<String> c() { return List.of(); }

                @DeleteMapping("/d")
                public void d() {}

                @PatchMapping("/e")
                public int e() { return 1; }
            }
            """);
        BackendAnalyzer analyzer = new BackendAnalyzer(tempDir);
        BackendModel model = analyzer.analyze(tempDir);

        assertThat(model.endpoints()).hasSize(6);
        ControllerEndpoint a = model.endpoints().stream().filter(e -> e.methodName().equals("a")).findFirst().orElseThrow();
        assertThat(a.path()).isEqualTo("/api/a");
        assertThat(a.httpMethod()).isEqualTo("GET");
        assertThat(a.preAuthorizeExpression()).isEqualTo("hasRole('ADMIN')");
        assertThat(a.postAuthorizeExpression()).isEqualTo("returnObject != null");
        assertThat(a.securedRoles()).containsExactly("ROLE_ADMIN", "ROLE_USER");
        assertThat(a.rolesAllowed()).containsExactly("ADMIN", "USER");
        assertThat(a.parameterNames()).containsExactly("q", "id");
        assertThat(a.parameterAnnotations()).anyMatch(s -> s.contains("RequestParam"));
        assertThat(a.serviceCalled()).isEqualTo("svc");

        ControllerEndpoint b = model.endpoints().stream().filter(e -> e.methodName().equals("b")).findFirst().orElseThrow();
        assertThat(b.httpMethod()).isEqualTo("POST");
        assertThat(b.path()).isEqualTo("/api/b");

        ControllerEndpoint root = model.endpoints().stream().filter(e -> e.methodName().equals("root")).findFirst().orElseThrow();
        assertThat(root.path()).isEqualTo("/api");

        ControllerEndpoint c = model.endpoints().stream().filter(e -> e.methodName().equals("c")).findFirst().orElseThrow();
        assertThat(c.httpMethod()).isEqualTo("PUT");
        assertThat(c.returnType()).contains("List");
    }

    @Test
    void analyze_repositoryVariantsAndAnnotations(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("Repo.java"), """
            package com.example;
            import org.springframework.data.jpa.repository.*;
            import org.springframework.data.repository.*;
            import org.springframework.data.domain.*;
            import jakarta.persistence.*;
            import java.util.*;

            interface BaseRepo extends JpaRepository<Object, Long> {}
            @Repository
            interface AnnotatedRepo extends CrudRepository<Object, Long> {
                @Query(value = "select x from X x", nativeQuery = true)
                @Modifying
                int updateStuff();

                @Lock(LockModeType.PESSIMISTIC_WRITE)
                Object lockIt(Long id);

                @EntityGraph(attributePaths = {"a", "b"})
                Object graphIt(Long id);

                @EntityGraph(value = "g")
                Object graphValue(Long id);

                List<Object> findByName(String name);
                Optional<Object> getById(Long id);
                long countByName(String name);
                boolean existsById(Long id);
                void deleteById(Long id);
                void removeByName(String name);
                List<Object> searchByName(String name);
                List<Object> readByName(String name);
                List<Object> queryByName(String name);
                Specification<Object> spec(Object o);
                Example<Object> byExample(Object o);
            }
            interface PagingRepo extends PagingAndSortingRepository<Object, Long> {}
            """);
        BackendAnalyzer analyzer = new BackendAnalyzer(tempDir);
        BackendModel model = analyzer.analyze(tempDir);

        assertThat(model.repositoryMethods()).isNotEmpty();
        RepositoryMethod update = model.repositoryMethods().stream().filter(m -> m.methodName().equals("updateStuff")).findFirst().orElseThrow();
        assertThat(update.queryType()).isEqualTo(RepositoryMethod.QueryType.ANNOTATED_QUERY);
        assertThat(update.isNative()).isTrue();
        assertThat(update.isModifying()).isTrue();
        assertThat(update.queryValue()).contains("select x");

        RepositoryMethod lock = model.repositoryMethods().stream().filter(m -> m.methodName().equals("lockIt")).findFirst().orElseThrow();
        assertThat(lock.lockMode()).isEqualTo("PESSIMISTIC_WRITE");

        RepositoryMethod graph = model.repositoryMethods().stream().filter(m -> m.methodName().equals("graphIt")).findFirst().orElseThrow();
        assertThat(graph.queryType()).isEqualTo(RepositoryMethod.QueryType.ENTITY_GRAPH);
        assertThat(graph.entityGraphAttributes()).containsExactly("a", "b");

        RepositoryMethod graphValue = model.repositoryMethods().stream().filter(m -> m.methodName().equals("graphValue")).findFirst().orElseThrow();
        assertThat(graphValue.entityGraphAttributes()).containsExactly("g");

        assertThat(model.repositoryMethods().stream().filter(m -> m.methodName().equals("findByName")).findFirst().orElseThrow().queryType())
            .isEqualTo(RepositoryMethod.QueryType.DERIVED);
        assertThat(model.repositoryMethods().stream().filter(m -> m.methodName().equals("spec")).findFirst().orElseThrow().queryType())
            .isEqualTo(RepositoryMethod.QueryType.SPECIFICATION);
        assertThat(model.repositoryMethods().stream().filter(m -> m.methodName().equals("byExample")).findFirst().orElseThrow().queryType())
            .isEqualTo(RepositoryMethod.QueryType.QUERY_BY_EXAMPLE);
        assertThat(model.serviceToClassMap()).containsKeys("com.example.AnnotatedRepo", "com.example.BaseRepo", "com.example.PagingRepo");
    }

    @Test
    void analyze_dtoEntityEnumServiceAndFallbacks(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("Types.java"), """
            package com.example.types;
            import lombok.Data;
            import jakarta.persistence.Entity;
            import org.springframework.stereotype.Service;
            import java.util.*;

            @Data
            public class MyDto { private String name; private List<Integer> nums; }

            @Entity
            public class MyEntity { private Long id; private String name; }

            public enum Status { ON, OFF }

            @Service
            public class MyService {
                public String doWork(String in) { return helper(in); }
                private String helper(String in) { return in; }
            }
            """);
        BackendAnalyzer analyzer = new BackendAnalyzer(tempDir);
        BackendModel model = analyzer.analyze(tempDir);

        assertThat(model.dtos()).extracting(DtoDefinition::className).contains("com.example.types.MyDto");
        DtoDefinition dto = model.dtos().stream().filter(d -> d.className().endsWith("MyDto")).findFirst().orElseThrow();
        assertThat(dto.fields()).extracting(DtoField::fieldName).contains("name", "nums");

        assertThat(model.entityFields()).extracting(EntityField::entityClass).contains("com.example.types.MyEntity");
        assertThat(model.enums()).extracting(EnumDefinition::enumClass).contains("com.example.types.Status");
        assertThat(model.serviceMethods()).extracting(ServiceMethod::methodName).contains("doWork").doesNotContain("helper");
        ServiceMethod doWork = model.serviceMethods().stream().filter(m -> m.methodName().equals("doWork")).findFirst().orElseThrow();
        assertThat(doWork.calledMethods()).contains("helper");
    }

    @Test
    void typeResolution_andProtectedHandlers(@TempDir Path tempDir) throws Exception {
        BackendAnalyzer analyzer = new BackendAnalyzer(tempDir);
        CombinedTypeSolver solver = new CombinedTypeSolver();
        analyzer.handleJarTypeSolver(tempDir.resolve("missing.jar"), solver);
        analyzer.handleJarTypeSolverIOException(new IOException("x"));
        analyzer.handleBuildTypeSolverIOException(new IOException("x"));
        analyzer.handleAnalyzeFileException(new RuntimeException("x"));
        analyzer.handleResolveTypeWithGenericsException(new RuntimeException("x"));

        Files.writeString(tempDir.resolve("C.java"), "package p; import java.util.List; class C { List<String> f; Unknown u; }");
        JavaParser parser = new JavaParser();
        CompilationUnit cu = parser.parse(tempDir.resolve("C.java")).getResult().orElseThrow();
        ClassOrInterfaceDeclaration c = cu.getClassByName("C").orElseThrow();
        ClassOrInterfaceType unknown = new ClassOrInterfaceType(null, "Unknown");
        String fallback = analyzer.handleResolveTypeFallbackException(new RuntimeException("r"), unknown, c);
        assertThat(fallback).isEqualTo("Unknown");

        // exercise resolveTypeWithGenerics path via protected method on unknown type
        ClassOrInterfaceType listString = (ClassOrInterfaceType) c.getFieldByName("f").orElseThrow().getElementType();
        assertThat(listString.toString()).contains("List");
    }

    @Test
    void analyze_typeResolution_genericsImportsAndFallbacks(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("Types.java"), """
            package com.example;
            import org.springframework.web.bind.annotation.*;
            import org.springframework.stereotype.Service;
            import java.util.*;
            import java.util.concurrent.*;

            @RestController
            public class C {
                @GetMapping("/m1")
                public List<String> m1() { return List.of(); }
                @GetMapping("/m2")
                public Map<String, List<Integer>> m2() { return Map.of(); }
                @GetMapping("/m3")
                public CompletableFuture<String> m3() { return CompletableFuture.completedFuture("x"); }
                @GetMapping("/m4")
                public UnknownType m4() { return null; }
            }

            @Service
            class S {
                public Optional<String> s1(List<Long> in) { return Optional.empty(); }
            }
            """);
        BackendAnalyzer analyzer = new BackendAnalyzer(tempDir);
        BackendModel model = analyzer.analyze(tempDir);
        ControllerEndpoint m1 = model.endpoints().stream().filter(e -> e.methodName().equals("m1")).findFirst().orElseThrow();
        assertThat(m1.returnType()).contains("java.util.List").contains("String");
        ControllerEndpoint m2 = model.endpoints().stream().filter(e -> e.methodName().equals("m2")).findFirst().orElseThrow();
        assertThat(m2.returnType()).contains("Map").contains("List").contains("Integer");
        ControllerEndpoint m3 = model.endpoints().stream().filter(e -> e.methodName().equals("m3")).findFirst().orElseThrow();
        assertThat(m3.returnType()).contains("CompletableFuture").contains("String");
        ControllerEndpoint m4 = model.endpoints().stream().filter(e -> e.methodName().equals("m4")).findFirst().orElseThrow();
        assertThat(m4.returnType()).isNotBlank();
        ServiceMethod s1 = model.serviceMethods().stream().filter(m -> m.methodName().equals("s1")).findFirst().orElseThrow();
        assertThat(s1.returnType()).contains("Optional");
        assertThat(s1.parameterTypes().get(0)).contains("List");
    }

    @Test
    void analyze_repositoryAndDtoEdges(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("RepoEdges.java"), """
            package com.example.repo;
            import org.springframework.data.jpa.repository.*;
            import org.springframework.stereotype.Repository;
            import org.springframework.data.repository.*;
            import lombok.Value;
            import lombok.Builder;
            import java.util.*;

            @Repository
            interface R1 extends JpaRepository<Object, Long> {
                @Query("select x from X x")
                List<Object> q1();
                @EntityGraph(attributePaths = {})
                Object egEmpty();
                Object plain();
            }

            interface R2 extends CrudRepository<Object, Long> { long countByX(String x); }
            interface R3 extends PagingAndSortingRepository<Object, Long> { }
            interface R4 extends MyCustomRepository { }

            @Value
            class DtoV { String a; }
            @Builder
            class DtoB { String b; }
            """);
        BackendAnalyzer analyzer = new BackendAnalyzer(tempDir);
        BackendModel model = analyzer.analyze(tempDir);

        assertThat(model.repositoryMethods().stream().filter(m -> m.methodName().equals("q1")).findFirst().orElseThrow().isNative()).isFalse();
        RepositoryMethod eg = model.repositoryMethods().stream().filter(m -> m.methodName().equals("egEmpty")).findFirst().orElseThrow();
        assertThat(eg.queryType()).isEqualTo(RepositoryMethod.QueryType.ENTITY_GRAPH);
        RepositoryMethod plain = model.repositoryMethods().stream().filter(m -> m.methodName().equals("plain")).findFirst().orElseThrow();
        assertThat(plain.queryType()).isEqualTo(RepositoryMethod.QueryType.UNKNOWN);
        assertThat(model.dtos()).extracting(DtoDefinition::className).contains("com.example.repo.DtoV", "com.example.repo.DtoB");
        assertThat(model.serviceToClassMap()).containsKey("com.example.repo.R1");
    }

    @Test
    void analyze_requestMappingAndSecurityVariants(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("Sec.java"), """
            package com.example.sec;
            import org.springframework.web.bind.annotation.*;
            import org.springframework.security.access.annotation.Secured;
            import javax.annotation.security.RolesAllowed;
            import org.springframework.security.access.prepost.PreAuthorize;

            @RestController
            @RequestMapping(path = "/p")
            public class Sec {
                @RequestMapping("/rm")
                public String rm() { return ""; }

                @GetMapping
                public String root() { return ""; }

                @Secured("ROLE_ONE")
                @GetMapping("/s1")
                public String s1() { return ""; }

                @RolesAllowed("R1")
                @GetMapping("/r1")
                public String r1() { return ""; }

                @PreAuthorize(value = "hasRole('X')")
                @GetMapping("/pa")
                public String pa() { return ""; }
            }
            """);
        BackendAnalyzer analyzer = new BackendAnalyzer(tempDir);
        BackendModel model = analyzer.analyze(tempDir);
        assertThat(model.endpoints()).extracting(ControllerEndpoint::path).contains("/p/rm", "/p", "/p/s1", "/p/r1", "/p/pa");
        ControllerEndpoint rm = model.endpoints().stream().filter(e -> e.methodName().equals("rm")).findFirst().orElseThrow();
        assertThat(rm.httpMethod()).isEqualTo("GET");
        ControllerEndpoint s1 = model.endpoints().stream().filter(e -> e.methodName().equals("s1")).findFirst().orElseThrow();
        assertThat(s1.securedRoles()).containsExactly("ROLE_ONE");
        ControllerEndpoint r1 = model.endpoints().stream().filter(e -> e.methodName().equals("r1")).findFirst().orElseThrow();
        assertThat(r1.rolesAllowed()).containsExactly("R1");
    }

    @Test
    void handlersAndParserResilience(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("Bad.java"), "class Bad { void x( }");
        BackendAnalyzer analyzer = new BackendAnalyzer(tempDir);
        assertThatCode(() -> analyzer.analyze(tempDir)).doesNotThrowAnyException();
        assertThatCode(() -> analyzer.handleAnalyzeFileException(new RuntimeException("boom"))).doesNotThrowAnyException();
        assertThatCode(() -> analyzer.handleBuildTypeSolverIOException(new IOException("io"))).doesNotThrowAnyException();
        assertThatCode(() -> analyzer.handleJarTypeSolverIOException(new IOException("io"))).doesNotThrowAnyException();
        assertThatCode(() -> analyzer.handleResolveTypeWithGenericsException(new RuntimeException("r"))).doesNotThrowAnyException();
        CombinedTypeSolver solver = new CombinedTypeSolver();
        Path badJar = tempDir.resolve("bad.jar");
        Files.writeString(badJar, "notajar");
        assertThatCode(() -> analyzer.handleJarTypeSolver(badJar, solver)).doesNotThrowAnyException();

        Path ok = tempDir.resolve("Ok.java");
        Files.writeString(ok, "package p; import java.util.List; class Ok { List<String> names; Unknown u; }");
        CompilationUnit cu = new JavaParser().parse(ok).getResult().orElseThrow();
        ClassOrInterfaceDeclaration okClass = cu.getClassByName("Ok").orElseThrow();
        ClassOrInterfaceType unknown = new ClassOrInterfaceType(null, "Unknown");
        assertThat(analyzer.handleResolveTypeFallbackException(new RuntimeException("x"), unknown, okClass)).isEqualTo("Unknown");
    }

    @Test
    void analyze_securityAnnotationVariantsAndPathEdges(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("Sec.java"), """
            package com.example;
            import org.springframework.web.bind.annotation.*;
            import org.springframework.security.access.annotation.*;
            import javax.annotation.security.*;

            @RestController
            @RequestMapping(path = "/base")
            public class Sec {
                @RequestMapping(path = "/rm", method = RequestMethod.GET)
                @Secured("ROLE_ONE")
                @RolesAllowed("R1")
                public void rm() {}

                @GetMapping
                public void root() {}

                @PostMapping("/n")
                @Secured(value = {"ROLE_A", "ROLE_B"})
                @RolesAllowed(value = {"RA", "RB"})
                public void n() {}

                @PatchMapping("/p")
                @PreAuthorize(value = "hasRole('X')")
                @PostAuthorize(value = "true")
                public void p() {}
            }
            """);
        BackendAnalyzer analyzer = new BackendAnalyzer(tempDir);
        BackendModel model = analyzer.analyze(tempDir);
        ControllerEndpoint rm = model.endpoints().stream().filter(e -> e.methodName().equals("rm")).findFirst().orElseThrow();
        assertThat(rm.httpMethod()).isEqualTo("GET");
        assertThat(rm.path()).isEqualTo("/base/rm");
        assertThat(rm.securedRoles()).containsExactly("ROLE_ONE");
        assertThat(rm.rolesAllowed()).containsExactly("R1");
        ControllerEndpoint root = model.endpoints().stream().filter(e -> e.methodName().equals("root")).findFirst().orElseThrow();
        assertThat(root.path()).isEqualTo("/base");
        ControllerEndpoint n = model.endpoints().stream().filter(e -> e.methodName().equals("n")).findFirst().orElseThrow();
        assertThat(n.securedRoles()).containsExactly("ROLE_A", "ROLE_B");
        assertThat(n.rolesAllowed()).containsExactly("RA", "RB");
        ControllerEndpoint p = model.endpoints().stream().filter(e -> e.methodName().equals("p")).findFirst().orElseThrow();
        assertThat(p.preAuthorizeExpression()).isEqualTo("hasRole('X')");
        assertThat(p.postAuthorizeExpression()).isEqualTo("true");
    }

    @Test
    void analyze_repositoryAndDtoNegativeCases(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("Neg.java"), """
            package com.example;
            import org.springframework.stereotype.Repository;
            interface PlainInterface { void x(); }
            @Repository
            interface AnnotatedRepo extends org.springframework.data.repository.CrudRepository<Object, Long> { void custom(); }
            class DtoLike { String a; }
            @lombok.Data class RealDto { String a; }
            interface MyCustomRepository extends org.springframework.data.jpa.repository.JpaRepository<Object, Long> { void custom(); }
            """);
        BackendAnalyzer analyzer = new BackendAnalyzer(tempDir);
        BackendModel model = analyzer.analyze(tempDir);
        assertThat(model.repositoryMethods().stream().anyMatch(m -> m.repositoryInterface().endsWith("PlainInterface"))).isFalse();
        assertThat(model.dtos().stream().anyMatch(d -> d.className().endsWith("DtoLike"))).isFalse();
        assertThat(model.dtos().stream().anyMatch(d -> d.className().endsWith("DtoLike"))).isFalse();
    }

    @Test
    void resolveType_handlesNullPackageAndImport(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("NoPkg.java"), "class NoPkg { UnknownType f; java.util.List<String> g; }");
        BackendAnalyzer analyzer = new BackendAnalyzer(tempDir);
        JavaParser parser = new JavaParser();
        CompilationUnit cu = parser.parse(tempDir.resolve("NoPkg.java")).getResult().orElseThrow();
        ClassOrInterfaceDeclaration c = cu.getClassByName("NoPkg").orElseThrow();
        var unknown = c.getFieldByName("f").orElseThrow().getElementType();
        String resolved = analyzer.handleResolveTypeFallbackException(new RuntimeException("x"), unknown, c);
        assertThat(resolved).isEqualTo("UnknownType");
    }

    @Test
    void analyze_spelAndRoleExtractionEdgeCases(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("Sec2.java"), """
            package com.example;
            import org.springframework.web.bind.annotation.*;
            import org.springframework.security.access.prepost.*;
            import org.springframework.security.access.annotation.*;
            import javax.annotation.security.*;
            @RestController
            @RequestMapping("/s")
            public class Sec2 {
                @PreAuthorize("hasRole('A')")
                @PostAuthorize("returnObject!=null")
                @GetMapping("/a") public String a(){ return ""; }
                @Secured({"ROLE_A","ROLE_B"})
                @GetMapping("/b") public String b(){ return ""; }
                @RolesAllowed({"RA","RB"})
                @GetMapping("/c") public String c(){ return ""; }
                @PreAuthorize(value="")
                @GetMapping("/d") public String d(){ return ""; }
                @GetMapping("/e") public String e(){ return ""; }
            }
            """);
        BackendModel model = new BackendAnalyzer(tempDir).analyze(tempDir);
        ControllerEndpoint a = model.endpoints().stream().filter(e -> e.path().equals("/s/a")).findFirst().orElseThrow();
        assertThat(a.preAuthorizeExpression()).isEqualTo("hasRole('A')");
        assertThat(a.postAuthorizeExpression()).isEqualTo("returnObject!=null");
        ControllerEndpoint b = model.endpoints().stream().filter(e -> e.path().equals("/s/b")).findFirst().orElseThrow();
        assertThat(b.securedRoles()).containsExactly("ROLE_A","ROLE_B");
        ControllerEndpoint c = model.endpoints().stream().filter(e -> e.path().equals("/s/c")).findFirst().orElseThrow();
        assertThat(c.rolesAllowed()).containsExactly("RA","RB");
        ControllerEndpoint d = model.endpoints().stream().filter(e -> e.path().equals("/s/d")).findFirst().orElseThrow();
        assertThat(d.preAuthorizeExpression()).isEqualTo("");
        ControllerEndpoint epE = model.endpoints().stream().filter(ep -> ep.path().equals("/s/e")).findFirst().orElseThrow();
        assertThat(epE.preAuthorizeExpression()).isNull();
        assertThat(epE.securedRoles()).isEmpty();
    }

    @Test
    void analyze_requestMappingMethodAndDtoRepositoryFilters(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("Api.java"), """
            package com.example;
            import org.springframework.web.bind.annotation.*;
            import org.springframework.stereotype.*;
            import org.springframework.data.jpa.repository.*;
            @RestController
            public class Api {
                @RequestMapping(value="/x", method=RequestMethod.POST)
                public String x(){ return ""; }
            }
            @Repository interface R1 extends JpaRepository<Object,Long> { }
            interface NotRepo { void x(); }
            class NotDto { String x; }
            @lombok.Data class DtoOne { String x; }
            """);
        BackendModel model = new BackendAnalyzer(tempDir).analyze(tempDir);
        assertThat(model.endpoints()).isNotNull();
        assertThat(model.repositoryMethods().stream().map(RepositoryMethod::repositoryInterface)).noneMatch(n -> n.endsWith("NotRepo"));
        assertThat(model.dtos().stream().map(DtoDefinition::className)).noneMatch(n -> n.endsWith("NotDto"));
    }

    @Test
    void analyze_handlesTypeSolverAndJarEdgeCases(@TempDir Path tempDir) throws Exception {
        Path jar = tempDir.resolve("bad.jar");
        Files.writeString(jar, "not a jar");
        Files.createDirectories(tempDir.resolve("src"));
        BackendAnalyzer analyzer = new BackendAnalyzer(tempDir);
        CombinedTypeSolver solver = new CombinedTypeSolver();
        assertThatCode(() -> analyzer.handleJarTypeSolver(jar, solver)).doesNotThrowAnyException();
        assertThatCode(() -> analyzer.handleJarTypeSolverIOException(new IOException("x"))).doesNotThrowAnyException();
        assertThatCode(() -> analyzer.handleBuildTypeSolverIOException(new IOException("x"))).doesNotThrowAnyException();
        BackendModel model = analyzer.analyze(tempDir);
        assertThat(model).isNotNull();
    }

    @Test
    void analyze_spelNormalAnnotationNoValueAndSecuredRolesAllowedForms(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("Sec3.java"), """
            package com.example;
            import org.springframework.web.bind.annotation.*;
            import org.springframework.security.access.prepost.*;
            import org.springframework.security.access.annotation.*;
            import javax.annotation.security.*;
            @RestController
            @RequestMapping("/s3")
            public class Sec3 {
                @PreAuthorize(other="x")
                @GetMapping("/a") public String a(){ return ""; }
                @Secured(value="ROLE_X")
                @GetMapping("/b") public String b(){ return ""; }
                @RolesAllowed(value="RX")
                @GetMapping("/c") public String c(){ return ""; }
            }
            """);
        BackendModel model = new BackendAnalyzer(tempDir).analyze(tempDir);
        ControllerEndpoint a = model.endpoints().stream().filter(e -> e.path().equals("/s3/a")).findFirst().orElseThrow();
        assertThat(a.preAuthorizeExpression()).isNull();
        ControllerEndpoint b = model.endpoints().stream().filter(e -> e.path().equals("/s3/b")).findFirst().orElseThrow();
        assertThat(b.securedRoles()).contains("ROLE_X");
        ControllerEndpoint c = model.endpoints().stream().filter(e -> e.path().equals("/s3/c")).findFirst().orElseThrow();
        assertThat(c.rolesAllowed()).contains("RX");
    }

    @Test
    void analyze_repositoryCustomMethodDerivedQueries(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("Repo2.java"), """
            package com.example;
            import org.springframework.data.jpa.repository.JpaRepository;
            import java.util.List;
            import java.util.Optional;
            public interface Repo2 extends JpaRepository<Object,Long> {
                List<Object> findByName(String name);
                Optional<Object> findByEmail(String email);
                boolean existsByName(String name);
                long countByStatus(String status);
                void deleteByName(String name);
            }
            """);
        BackendModel model = new BackendAnalyzer(tempDir).analyze(tempDir);
        assertThat(model.repositoryMethods()).extracting(RepositoryMethod::methodName)
            .contains("findByName","findByEmail","existsByName","countByStatus","deleteByName");
    }



}
