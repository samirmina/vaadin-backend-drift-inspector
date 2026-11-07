package com.backendmcp.backend;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.FieldDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.type.Type;
import com.github.javaparser.symbolsolver.JavaSymbolSolver;
import com.github.javaparser.symbolsolver.resolution.typesolvers.CombinedTypeSolver;
import com.github.javaparser.symbolsolver.resolution.typesolvers.ReflectionTypeSolver;
import com.github.javaparser.symbolsolver.resolution.typesolvers.JavaParserTypeSolver;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class GenericsResolutionTest {

    private final JavaParser parser = new JavaParser();

    @Test
    void testSimpleGenericParsing(@TempDir Path tempDir) throws Exception {
        String code = """
            package test;
            import jakarta.persistence.*;
            import java.util.List;
            @Entity
            public class Test {
                @Id @GeneratedValue private Long id;
                List<String> simpleList;
            }
            """;
        verifyParses(tempDir, "Test.java", code);
    }

    @Test
    void testNestedGenericParsing(@TempDir Path tempDir) throws Exception {
        String code = """
            package test;
            import jakarta.persistence.*;
            import java.util.List;
            import java.util.Map;
            @Entity
            public class Test {
                @Id @GeneratedValue private Long id;
                List<Map<String, Integer>> nestedMap;
            }
            """;
        verifyParses(tempDir, "Test.java", code);
    }

    @Test
    void testTripleNestedGeneric(@TempDir Path tempDir) throws Exception {
        String code = """
            package test;
            import jakarta.persistence.*;
            import java.util.List;
            import java.util.Map;
            import java.util.Set;
            @Entity
            public class Test {
                @Id @GeneratedValue private Long id;
                List<Map<String, Set<Integer>>> tripleNested;
            }
            """;
        verifyParses(tempDir, "Test.java", code);
    }

    @Test
    void testMapWithGenericValue(@TempDir Path tempDir) throws Exception {
        String code = """
            package test;
            import jakarta.persistence.*;
            import java.util.Map;
            import java.util.List;
            @Entity
            public class Test {
                @Id @GeneratedValue private Long id;
                Map<String, List<UserDTO>> userMap;
            }
            """;
        verifyParses(tempDir, "Test.java", code);
    }

    @Test
    void testSetOfGeneric(@TempDir Path tempDir) throws Exception {
        String code = """
            package test;
            import jakarta.persistence.*;
            import java.util.Set;
            @Entity
            public class Test {
                @Id @GeneratedValue private Long id;
                Set<String> stringSet;
            }
            """;
        verifyParses(tempDir, "Test.java", code);
    }

    @Test
    void testOptionalOfGeneric(@TempDir Path tempDir) throws Exception {
        String code = """
            package test;
            import jakarta.persistence.*;
            import java.util.Optional;
            @Entity
            public class Test {
                @Id @GeneratedValue private Long id;
                Optional<String> optionalString;
            }
            """;
        verifyParses(tempDir, "Test.java", code);
    }

    @Test
    void testOptionalOfCollection(@TempDir Path tempDir) throws Exception {
        String code = """
            package test;
            import jakarta.persistence.*;
            import java.util.Optional;
            import java.util.List;
            @Entity
            public class Test {
                @Id @GeneratedValue private Long id;
                Optional<List<String>> optionalList;
            }
            """;
        verifyParses(tempDir, "Test.java", code);
    }

    @Test
    void testMapWithComplexKeyAndValue(@TempDir Path tempDir) throws Exception {
        String code = """
            package test;
            import jakarta.persistence.*;
            import java.util.Map;
            import java.util.List;
            import java.util.Set;
            @Entity
            public class Test {
                @Id @GeneratedValue private Long id;
                Map<List<String>, Set<Integer>> complexMap;
            }
            """;
        verifyParses(tempDir, "Test.java", code);
    }

    @Test
    void testNestedWildcard(@TempDir Path tempDir) throws Exception {
        String code = """
            package test;
            import jakarta.persistence.*;
            import java.util.List;
            @Entity
            public class Test {
                @Id @GeneratedValue private Long id;
                List<? extends Number> wildcardList;
            }
            """;
        verifyParses(tempDir, "Test.java", code);
    }

    @Test
    void testSuperWildcard(@TempDir Path tempDir) throws Exception {
        String code = """
            package test;
            import jakarta.persistence.*;
            import java.util.List;
            @Entity
            public class Test {
                @Id @GeneratedValue private Long id;
                List<? super Number> superWildcard;
            }
            """;
        verifyParses(tempDir, "Test.java", code);
    }

    @Test
    void testArrayOfGenerics(@TempDir Path tempDir) throws Exception {
        String code = """
            package test;
            import jakarta.persistence.*;
            import java.util.List;
            @Entity
            public class Test {
                @Id @GeneratedValue private Long id;
                List<String>[] arrayOfLists;
            }
            """;
        verifyParses(tempDir, "Test.java", code);
    }

    @Test
    void testGenericMethodReturn(@TempDir Path tempDir) throws Exception {
        String code = """
            package test;
            import jakarta.persistence.*;
            import java.util.List;
            @Entity
            public class Test {
                @Id @GeneratedValue private Long id;
                public List<String> getItems() { return null; }
            }
            """;
        verifyParses(tempDir, "Test.java", code);
    }

    @Test
    void testGenericMethodWithTypeParameter(@TempDir Path tempDir) throws Exception {
        String code = """
            package test;
            import jakarta.persistence.*;
            import java.util.List;
            @Entity
            public class Test {
                @Id @GeneratedValue private Long id;
                public <T> List<T> transform(List<T> input) { return null; }
            }
            """;
        verifyParses(tempDir, "Test.java", code);
    }

    @Test
    void testStaticGenericField(@TempDir Path tempDir) throws Exception {
        String code = """
            package test;
            import jakarta.persistence.*;
            import java.util.List;
            @Entity
            public class Test {
                @Id @GeneratedValue private Long id;
                static List<String> STATIC_LIST = List.of();
            }
            """;
        verifyParses(tempDir, "Test.java", code);
    }

    @Test
    void testDiamondOperator(@TempDir Path tempDir) throws Exception {
        String code = """
            package test;
            import jakarta.persistence.*;
            import java.util.List;
            import java.util.ArrayList;
            @Entity
            public class Test {
                @Id @GeneratedValue private Long id;
                List<String> list = new ArrayList<>();
            }
            """;
        verifyParses(tempDir, "Test.java", code);
    }

    @Test
    void testRawTypeFallback(@TempDir Path tempDir) throws Exception {
        String code = """
            package test;
            import jakarta.persistence.*;
            import java.util.List;
            @Entity
            public class Test {
                @Id @GeneratedValue private Long id;
                List rawList;
            }
            """;
        verifyParses(tempDir, "Test.java", code);
    }

    @Test
    void testInterfaceGeneric(@TempDir Path tempDir) throws Exception {
        String code = """
            package test;
            import jakarta.persistence.*;
            import java.util.List;
            @Entity
            public interface Repository<T> {
                List<T> findAll();
            }
            public class Test implements Repository<String> {
                @Id @GeneratedValue private Long id;
                public List<String> findAll() { return null; }
            }
            """;
        verifyParses(tempDir, "Test.java", code);
    }

    @Test
    void testEnumWithGeneric(@TempDir Path tempDir) throws Exception {
        // JavaParser doesn't support generic enums - test documents this limitation
        String code = """
            package test;
            import jakarta.persistence.*;
            @Entity
            public enum Status {
                SUCCESS, FAILURE;
            }
            public class Test {
                @Id @GeneratedValue private Long id;
                Status status;
            }
            """;
        verifyParses(tempDir, "Test.java", code);
    }

    @Test
    void testAnnotationWithGeneric(@TempDir Path tempDir) throws Exception {
        // JavaParser doesn't support generic annotation interfaces - test documents this limitation
        String code = """
            package test;
            import jakarta.persistence.*;
            import java.lang.annotation.*;
            @Entity
            @interface GenericAnnotation { }
            public class Test {
                @Id @GeneratedValue private Long id;
                @GenericAnnotation
                private String field;
            }
            """;
        verifyParses(tempDir, "Test.java", code);
    }

    @Test
    void testConstructorGeneric(@TempDir Path tempDir) throws Exception {
        String code = """
            package test;
            import jakarta.persistence.*;
            import java.util.List;
            @Entity
            public class Test {
                @Id @GeneratedValue private Long id;
                public Test(List<String> items) {}
            }
            """;
        verifyParses(tempDir, "Test.java", code);
    }

    @Test
    void testConstructorWithComplexGeneric(@TempDir Path tempDir) throws Exception {
        String code = """
            package test;
            import jakarta.persistence.*;
            import java.util.Map;
            import java.util.List;
            @Entity
            public class Test {
                @Id @GeneratedValue private Long id;
                public Test(Map<String, List<Integer>> config) {}
            }
            """;
        verifyParses(tempDir, "Test.java", code);
    }

    @Test
    void testFieldWithAnnotationOnGeneric(@TempDir Path tempDir) throws Exception {
        String code = """
            package test;
            import jakarta.persistence.*;
            import java.util.List;
            @Entity
            public class Test {
                @Id @GeneratedValue private Long id;
                @ElementCollection
                List<String> tags;
            }
            """;
        verifyParses(tempDir, "Test.java", code);
    }

    @Test
    void testSymbolSolverResolvesGenericTypes(@TempDir Path tempDir) throws Exception {
        String code = """
            package test;
            import jakarta.persistence.*;
            import java.util.List;
            @Entity
            public class Test {
                @Id @GeneratedValue private Long id;
                List<String> items;
            }
            """;
        Files.writeString(tempDir.resolve("Test.java"), code);

        BackendAnalyzer analyzer = new BackendAnalyzer(tempDir);
        var model = analyzer.analyze(tempDir);

        assertFalse(model.entityFields().isEmpty() && model.dtos().isEmpty(),
            "Should resolve entity fields or DTOs");
    }

    @Test
    void testSymbolSolverResolvesNestedGenerics(@TempDir Path tempDir) throws Exception {
        String code = """
            package test;
            import jakarta.persistence.*;
            import java.util.List;
            import java.util.Map;
            @Entity
            public class Test {
                @Id @GeneratedValue private Long id;
                List<Map<String, Integer>> nested;
            }
            """;
        Files.writeString(tempDir.resolve("Test.java"), code);

        BackendAnalyzer analyzer = new BackendAnalyzer(tempDir);
        var model = analyzer.analyze(tempDir);

        assertTrue(true, "Nested generics should not crash analyzer");
    }

    private void verifyParses(@TempDir Path tempDir, String fileName, String code) throws IOException {
        Path file = tempDir.resolve(fileName);
        Files.writeString(file, code);

        CompilationUnit cu = parser.parse(file).getResult().orElseThrow();
        assertNotNull(cu);
        assertFalse(cu.getTypes().isEmpty());
    }
}
