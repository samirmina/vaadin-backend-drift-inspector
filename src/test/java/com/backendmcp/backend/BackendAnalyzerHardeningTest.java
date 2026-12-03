package com.backendmcp.backend;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.expr.SingleMemberAnnotationExpr;
import com.github.javaparser.ast.type.ClassOrInterfaceType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

class BackendAnalyzerHardeningTest {

    @Test
    void requestMappingAndSecurityAnnotationBranches(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("C.java"), """
            package com.ex;
            import org.springframework.web.bind.annotation.*;
            import org.springframework.security.access.prepost.*;
            import javax.annotation.security.*;
            @RestController
            @RequestMapping(path="/base")
            public class C {
                @RequestMapping(value="/a", method=RequestMethod.DELETE)
                public void a() {}
                @GetMapping
                public void root() {}
                @PostMapping("/b")
                @PreAuthorize("hasRole('A')")
                @PostAuthorize("true")
                @Secured("ROLE_ONE")
                @RolesAllowed("R1")
                public String b() { return "x"; }
                @PutMapping("/c")
                @Secured({"ROLE_A","ROLE_B"})
                @RolesAllowed({"RA","RB"})
                public void c() {}
            }
            """);
        BackendAnalyzer analyzer = new BackendAnalyzer(tempDir);
        BackendModel model = analyzer.analyze(tempDir);
        assertThat(model.endpoints()).extracting(ControllerEndpoint::httpMethod).contains("DELETE","GET","POST","PUT");
        ControllerEndpoint a = model.endpoints().stream().filter(e -> e.methodName().equals("a")).findFirst().orElseThrow();
        assertThat(a.path()).isEqualTo("/base/a");
        ControllerEndpoint root = model.endpoints().stream().filter(e -> e.methodName().equals("root")).findFirst().orElseThrow();
        assertThat(root.path()).isEqualTo("/base");
        ControllerEndpoint b = model.endpoints().stream().filter(e -> e.methodName().equals("b")).findFirst().orElseThrow();
        assertThat(b.preAuthorizeExpression()).isEqualTo("hasRole('A')");
        assertThat(b.postAuthorizeExpression()).isEqualTo("true");
        assertThat(b.securedRoles()).containsExactly("ROLE_ONE");
        assertThat(b.rolesAllowed()).containsExactly("R1");
        ControllerEndpoint c = model.endpoints().stream().filter(e -> e.methodName().equals("c")).findFirst().orElseThrow();
        assertThat(c.securedRoles()).containsExactly("ROLE_A","ROLE_B");
        assertThat(c.rolesAllowed()).containsExactly("RA","RB");
    }

    @Test
    void typeResolutionFallbackAndGenericExtraction(@TempDir Path tempDir) throws Exception {
        BackendAnalyzer analyzer = new BackendAnalyzer(tempDir);
        Files.writeString(tempDir.resolve("T.java"), "package p; import java.util.*; class T { List<String> a; Map<String,List<Integer>> b; Unknown c; }");
        JavaParser parser = new JavaParser();
        var cu = parser.parse(tempDir.resolve("T.java")).getResult().orElseThrow();
        ClassOrInterfaceDeclaration t = cu.getClassByName("T").orElseThrow();
        ClassOrInterfaceType listString = (ClassOrInterfaceType) t.getFieldByName("a").orElseThrow().getElementType();
        ClassOrInterfaceType unknown = (ClassOrInterfaceType) t.getFieldByName("c").orElseThrow().getElementType();
        String fb = analyzer.handleResolveTypeFallbackException(new RuntimeException("boom"), unknown, t);
        assertThat(fb).isEqualTo("Unknown");
        assertThat(listString.toString()).contains("List");
        BackendModel model = analyzer.analyze(tempDir);
        assertThat(model).isNotNull();
    }

    @Test
    void repositoryQueryTypePrecedenceAndAttributes(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("R.java"), """
            package com.ex;
            import org.springframework.data.jpa.repository.*;
            import org.springframework.data.domain.*;
            import jakarta.persistence.*;
            import java.util.*;
            public interface R extends JpaRepository<Object,Long> {
                @Query(value="select 1", nativeQuery=false) @Modifying int q();
                @Lock(LockModeType.PESSIMISTIC_READ) Object lock(Long id);
                @EntityGraph(attributePaths={"x","y"}) Object g1(Long id);
                @EntityGraph(value="named") Object g2(Long id);
                Specification<Object> spec(Object o);
                Example<Object> ex(Object o);
                Object findByX(String x);
                Object customName(String x);
            }
            """);
        BackendModel model = new BackendAnalyzer(tempDir).analyze(tempDir);
        assertThat(model.repositoryMethods().stream().filter(m->m.methodName().equals("q")).findFirst().orElseThrow().isNative()).isFalse();
        assertThat(model.repositoryMethods().stream().filter(m->m.methodName().equals("q")).findFirst().orElseThrow().isModifying()).isTrue();
        assertThat(model.repositoryMethods().stream().filter(m->m.methodName().equals("lock")).findFirst().orElseThrow().lockMode()).isEqualTo("PESSIMISTIC_READ");
        assertThat(model.repositoryMethods().stream().filter(m->m.methodName().equals("g1")).findFirst().orElseThrow().entityGraphAttributes()).containsExactly("x","y");
        assertThat(model.repositoryMethods().stream().filter(m->m.methodName().equals("g2")).findFirst().orElseThrow().entityGraphAttributes()).containsExactly("named");
        assertThat(model.repositoryMethods().stream().filter(m->m.methodName().equals("spec")).findFirst().orElseThrow().queryType()).isEqualTo(RepositoryMethod.QueryType.SPECIFICATION);
        assertThat(model.repositoryMethods().stream().filter(m->m.methodName().equals("ex")).findFirst().orElseThrow().queryType()).isEqualTo(RepositoryMethod.QueryType.QUERY_BY_EXAMPLE);
        assertThat(model.repositoryMethods().stream().filter(m->m.methodName().equals("findByX")).findFirst().orElseThrow().queryType()).isEqualTo(RepositoryMethod.QueryType.DERIVED);
        assertThat(model.repositoryMethods().stream().filter(m->m.methodName().equals("customName")).findFirst().orElseThrow().queryType()).isEqualTo(RepositoryMethod.QueryType.UNKNOWN);
    }

    @Test
    void dtoEntityEnumAndServiceExtraction(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("M.java"), """
            package com.ex;
            import lombok.*;
            import jakarta.persistence.*;
            import org.springframework.stereotype.*;
            @Data class D { String a; }
            @Entity class E { Long id; String n; }
            enum St { A, B }
            @Service class S { public String pub(){ return h(); } private String h(){ return "x"; } }
            """);
        BackendModel model = new BackendAnalyzer(tempDir).analyze(tempDir);
        assertThat(model.dtos()).anyMatch(d -> d.className().endsWith("D"));
        assertThat(model.entityFields()).anyMatch(f -> f.entityClass().endsWith("E") && f.fieldName().equals("id"));
        assertThat(model.enums()).anyMatch(e -> e.enumClass().endsWith("St") && e.values().equals(List.of("A","B")));
        assertThat(model.serviceMethods()).extracting(ServiceMethod::methodName).contains("pub").doesNotContain("h");
    }
}
