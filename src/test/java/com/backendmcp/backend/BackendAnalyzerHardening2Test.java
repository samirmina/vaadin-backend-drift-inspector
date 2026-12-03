package com.backendmcp.backend;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.type.ClassOrInterfaceType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

class BackendAnalyzerHardening2Test {

    @Test
    void repositoryInterfaceDetectionAndQueryDerivation(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("Repo.java"), """
            package com.ex;
            import org.springframework.stereotype.Repository;
            import org.springframework.data.jpa.repository.*;
            import java.util.*;
            @Repository
            interface ARepo { List<Object> findByName(String n); }
            interface BRepo extends CrudRepository<Object,Long> { Object getById(Long id); long countByName(String n); boolean existsById(Long id); void deleteById(Long id); void removeByName(String n); Object readById(Long id); Object queryById(Long id); Object searchByName(String n); Object custom(Long id); }
            interface NotRepo { void nope(); }
            """);
        BackendModel model = new BackendAnalyzer(tempDir).analyze(tempDir);
        assertThat(model.repositoryMethods()).extracting(RepositoryMethod::repositoryInterface).anyMatch(c -> c.endsWith("ARepo"));
        assertThat(model.repositoryMethods()).extracting(RepositoryMethod::repositoryInterface).anyMatch(c -> c.endsWith("BRepo"));
        assertThat(model.repositoryMethods().stream().filter(m -> m.methodName().equals("custom")).findFirst().orElseThrow().queryType()).isEqualTo(RepositoryMethod.QueryType.UNKNOWN);
        assertThat(model.repositoryMethods().stream().filter(m -> m.methodName().equals("findByName")).findFirst().orElseThrow().queryType()).isEqualTo(RepositoryMethod.QueryType.DERIVED);
        assertThat(model.repositoryMethods()).extracting(RepositoryMethod::methodName).doesNotContain("nope");
    }

    @Test
    void typeResolutionWithImportsPackageAndGenerics(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("Types.java"), """
            package com.ex;
            import java.util.List;
            import java.util.Map;
            import com.other.Foo;
            class Types { List<String> a; Map<String,List<Integer>> b; Foo c; Bar d; }
            class Bar {}
            """);
        BackendAnalyzer analyzer = new BackendAnalyzer(tempDir);
        JavaParser parser = new JavaParser();
        var cu = parser.parse(tempDir.resolve("Types.java")).getResult().orElseThrow();
        ClassOrInterfaceDeclaration t = cu.getClassByName("Types").orElseThrow();
        ClassOrInterfaceDeclaration bar = cu.getClassByName("Bar").orElseThrow();

        ClassOrInterfaceType fooType = (ClassOrInterfaceType) t.getFieldByName("c").orElseThrow().getElementType();
        ClassOrInterfaceType barType = (ClassOrInterfaceType) t.getFieldByName("d").orElseThrow().getElementType();
        String fooResolved = analyzer.handleResolveTypeFallbackException(new RuntimeException("x"), fooType, t);
        String barResolved = analyzer.handleResolveTypeFallbackException(new RuntimeException("x"), barType, t);
        assertThat(fooResolved).isIn("Foo", "com.other.Foo");
        assertThat(barResolved).isIn("Bar", "com.ex.Bar");

        BackendModel model = analyzer.analyze(tempDir);
        assertThat(model.entityFields()).isEmpty();
    }

    @Test
    void controllerRequestMappingVariantsAndParamExtraction(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("Ctrl.java"), """
            package com.ex;
            import org.springframework.web.bind.annotation.*;
            @RestController
            @RequestMapping("/api")
            class Ctrl {
              @RequestMapping(method=RequestMethod.PATCH, value="/p") void patch(@RequestBody String body, @RequestParam("q") String q, @PathVariable("id") Long id) {}
              @GetMapping(path="/g") String g(@RequestHeader("h") String h) { return "ok"; }
              @DeleteMapping void del() {}
            }
            """);
        BackendModel model = new BackendAnalyzer(tempDir).analyze(tempDir);
        assertThat(model.endpoints()).extracting(ControllerEndpoint::methodName).contains("patch","del");
        assertThat(model.endpoints()).anyMatch(e -> e.methodName().equals("patch") && "PATCH".equals(e.httpMethod()));
        assertThat(model.endpoints()).anyMatch(e -> e.methodName().equals("del") && "DELETE".equals(e.httpMethod()));
        assertThat(model.endpoints().stream().filter(e -> e.methodName().equals("patch")).findFirst().orElseThrow().parameterTypes()).hasSize(3);
    }

    @Test
    void parseStringArrayAndEntityDtoEnumExtraction(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("Model.java"), """
            package com.ex;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity class E { @Id Long id; String name; }
            @Data class D { String x; java.util.List<String> ys; }
            enum S { A,B }
            """);
        BackendModel model = new BackendAnalyzer(tempDir).analyze(tempDir);
        assertThat(model.entityFields()).anyMatch(f -> f.entityClass().endsWith("E") && f.getterName().equals("getId") && f.setterName().equals("setId"));
        assertThat(model.dtos()).anyMatch(d -> d.className().endsWith("D") && d.fields().stream().anyMatch(f -> f.fieldName().equals("ys")));
        assertThat(model.enums()).anyMatch(e -> e.enumClass().endsWith("S") && e.values().containsAll(java.util.List.of("A","B")));
    }

    @Test
    void resolveTypeWithGenericsAndContextBranches(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("G.java"), """
            package com.ex;
            import java.util.List;
            import com.other.Foo;
            class G { List<String> names; Foo foo; Bar bar; java.util.Set<Long> ids; }
            class Bar {}
            """);
        JavaParser parser = new JavaParser();
        var cu = parser.parse(tempDir.resolve("G.java")).getResult().orElseThrow();
        ClassOrInterfaceDeclaration g = cu.getClassByName("G").orElseThrow();
        BackendAnalyzer analyzer = new BackendAnalyzer(tempDir);
        ClassOrInterfaceType list = (ClassOrInterfaceType) g.getFieldByName("names").orElseThrow().getElementType();
        ClassOrInterfaceType foo = (ClassOrInterfaceType) g.getFieldByName("foo").orElseThrow().getElementType();
        ClassOrInterfaceType bar = (ClassOrInterfaceType) g.getFieldByName("bar").orElseThrow().getElementType();
        ClassOrInterfaceType set = (ClassOrInterfaceType) g.getFieldByName("ids").orElseThrow().getElementType();

        String r1 = analyzer.handleResolveTypeFallbackException(new RuntimeException(), list, g);
        String r2 = analyzer.handleResolveTypeFallbackException(new RuntimeException(), foo, g);
        String r3 = analyzer.handleResolveTypeFallbackException(new RuntimeException(), bar, g);
        String r4 = analyzer.handleResolveTypeFallbackException(new RuntimeException(), set, g);
        assertThat(r1).contains("List");
        assertThat(r2).isIn("Foo", "com.other.Foo");
        assertThat(r3).isIn("Bar", "com.ex.Bar");
        assertThat(r4).contains("Set");
    }

    @Test
    void repositoryAnnotationAndExtendedRepositoryVariants(@TempDir Path tempDir) throws Exception {
        Files.writeString(tempDir.resolve("R2.java"), """
            package com.ex;
            import org.springframework.stereotype.Repository;
            import org.springframework.data.repository.*;
            interface PlainRepo extends Repository<Object,Long> { Object findByX(String x); }
            @Repository interface AnnRepo { Object getById(Long id); }
            interface Paging extends PagingAndSortingRepository<Object,Long> { long countByX(String x); }
            """);
        BackendModel model = new BackendAnalyzer(tempDir).analyze(tempDir);
        assertThat(model.repositoryMethods()).extracting(RepositoryMethod::repositoryInterface)
                .anySatisfy(c -> assertThat(c).endsWith("PlainRepo"))
                .anySatisfy(c -> assertThat(c).endsWith("AnnRepo"))
                .anySatisfy(c -> assertThat(c).endsWith("Paging"));
        assertThat(model.repositoryMethods().stream().filter(m -> m.methodName().equals("countByX")).findFirst().orElseThrow().queryType())
                .isEqualTo(RepositoryMethod.QueryType.DERIVED);
    }
}
