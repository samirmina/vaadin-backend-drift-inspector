package com.backendmcp.analysis;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class AstAnalyzerTest {

    @TempDir
    Path tempDir;

    @Test
    void constructor_createsParserInstance() {
        AstAnalyzer analyzer = new AstAnalyzer();
        assertThat(analyzer).isNotNull();
    }

    @Test
    void analyze_parsesClassWithMethodsAndFields() throws IOException {
        String javaCode = """
            package com.example;
            
            public class UserService {
                private String name;
                private int id;
                
                public String getName() {
                    return name;
                }
                
                public void setName(String name) {
                    this.name = name;
                }
            }
            """;
        Path file = tempDir.resolve("UserService.java");
        Files.writeString(file, javaCode);

        AstAnalyzer analyzer = new AstAnalyzer();
        Map<String, List<String>> result = analyzer.analyze(file);

        assertThat(result).containsKeys("classes", "methods", "fields");
        assertThat(result.get("classes")).containsExactly("UserService");
        assertThat(result.get("methods")).containsExactlyInAnyOrder("getName", "setName");
        assertThat(result.get("fields")).containsExactlyInAnyOrder("name", "id");
        assertThat(result).doesNotContainKey("error");
    }

    @Test
    void analyze_parsesInterface() throws IOException {
        String javaCode = """
            package com.example;
            
            public interface Repository<T> {
                T findById(Long id);
                void save(T entity);
            }
            """;
        Path file = tempDir.resolve("Repository.java");
        Files.writeString(file, javaCode);

        AstAnalyzer analyzer = new AstAnalyzer();
        Map<String, List<String>> result = analyzer.analyze(file);

        assertThat(result.get("classes")).containsExactly("Repository");
        assertThat(result.get("methods")).containsExactlyInAnyOrder("findById", "save");
        assertThat(result.get("fields")).isEmpty();
    }

    @Test
    void analyze_parsesMultipleClassesInOneFile() throws IOException {
        String javaCode = """
            package com.example;
            
            public class First {
                private String field1;
                public void method1() {}
            }
            
            class Second {
                private int field2;
                public String method2() { return ""; }
            }
            """;
        Path file = tempDir.resolve("Multiple.java");
        Files.writeString(file, javaCode);

        AstAnalyzer analyzer = new AstAnalyzer();
        Map<String, List<String>> result = analyzer.analyze(file);

        assertThat(result.get("classes")).containsExactlyInAnyOrder("First", "Second");
        assertThat(result.get("methods")).containsExactlyInAnyOrder("method1", "method2");
        assertThat(result.get("fields")).containsExactlyInAnyOrder("field1", "field2");
    }

    @Test
    void analyze_parsesClassWithOnlyFields() throws IOException {
        String javaCode = """
            package com.example;
            
            public class DataRecord {
                private final String name;
                private final int value;
                private boolean active;
            }
            """;
        Path file = tempDir.resolve("DataRecord.java");
        Files.writeString(file, javaCode);

        AstAnalyzer analyzer = new AstAnalyzer();
        Map<String, List<String>> result = analyzer.analyze(file);

        assertThat(result.get("classes")).containsExactly("DataRecord");
        assertThat(result.get("methods")).isEmpty();
        assertThat(result.get("fields")).containsExactlyInAnyOrder("name", "value", "active");
    }

    @Test
    void analyze_parsesClassWithOnlyMethods() throws IOException {
        String javaCode = """
            package com.example;
            
            public class Utility {
                public static void helper() {}
                public String compute() { return "done"; }
                private int internal() { return 42; }
            }
            """;
        Path file = tempDir.resolve("Utility.java");
        Files.writeString(file, javaCode);

        AstAnalyzer analyzer = new AstAnalyzer();
        Map<String, List<String>> result = analyzer.analyze(file);

        assertThat(result.get("classes")).containsExactly("Utility");
        assertThat(result.get("methods")).containsExactlyInAnyOrder("helper", "compute", "internal");
        assertThat(result.get("fields")).isEmpty();
    }

    @Test
    void analyze_parsesEmptyClass() throws IOException {
        String javaCode = """
            package com.example;
            
            public class EmptyClass {
            }
            """;
        Path file = tempDir.resolve("EmptyClass.java");
        Files.writeString(file, javaCode);

        AstAnalyzer analyzer = new AstAnalyzer();
        Map<String, List<String>> result = analyzer.analyze(file);

        assertThat(result.get("classes")).containsExactly("EmptyClass");
        assertThat(result.get("methods")).isEmpty();
        assertThat(result.get("fields")).isEmpty();
    }

    @Test
    void analyze_returnsErrorForNonExistentFile() {
        Path file = tempDir.resolve("NonExistent.java");

        AstAnalyzer analyzer = new AstAnalyzer();
        Map<String, List<String>> result = analyzer.analyze(file);

        assertThat(result).containsKey("error");
        assertThat(result.get("error")).isNotEmpty();
        assertThat(result.get("error").get(0)).contains("NonExistent.java");
    }

    @Test
    void analyze_returnsErrorForInvalidJavaSyntax() throws IOException {
        String invalidCode = "public class Invalid { this is not valid java }";
        Path file = tempDir.resolve("Invalid.java");
        Files.writeString(file, invalidCode);

        AstAnalyzer analyzer = new AstAnalyzer();
        Map<String, List<String>> result = analyzer.analyze(file);

        assertThat(result).containsKeys("classes", "methods", "fields");
        assertThat(result.get("classes")).isEmpty();
        assertThat(result.get("methods")).isEmpty();
        assertThat(result.get("fields")).isEmpty();
    }

    @Test
    void analyze_parsesClassWithGenericsAndAnnotations() throws IOException {
        String javaCode = """
            package com.example;
            
            import javax.persistence.Entity;
            import javax.persistence.Id;
            
            @Entity
            public class EntityClass<T> {
                @Id
                private Long id;
                private T data;
                
                public Long getId() { return id; }
                public void setId(Long id) { this.id = id; }
                public T getData() { return data; }
            }
            """;
        Path file = tempDir.resolve("EntityClass.java");
        Files.writeString(file, javaCode);

        AstAnalyzer analyzer = new AstAnalyzer();
        Map<String, List<String>> result = analyzer.analyze(file);

        assertThat(result.get("classes")).containsExactly("EntityClass");
        assertThat(result.get("methods")).containsExactlyInAnyOrder("getId", "setId", "getData");
        assertThat(result.get("fields")).containsExactlyInAnyOrder("id", "data");
    }

    @Test
    void analyze_parsesEnum() throws IOException {
        String javaCode = """
            package com.example;
            
            public enum Status {
                ACTIVE, INACTIVE, PENDING
            }
            """;
        Path file = tempDir.resolve("Status.java");
        Files.writeString(file, javaCode);

        AstAnalyzer analyzer = new AstAnalyzer();
        Map<String, List<String>> result = analyzer.analyze(file);

        assertThat(result.get("classes")).isEmpty();
        assertThat(result.get("methods")).isEmpty();
        assertThat(result.get("fields")).isEmpty();
    }

    @Test
    void analyze_parsesRecord() throws IOException {
        String javaCode = """
            package com.example;
            
            public record Person(String name, int age) {}
            """;
        Path file = tempDir.resolve("Person.java");
        Files.writeString(file, javaCode);

        AstAnalyzer analyzer = new AstAnalyzer();
        Map<String, List<String>> result = analyzer.analyze(file);

        assertThat(result.get("classes")).isEmpty();
        assertThat(result.get("methods")).isEmpty();
        assertThat(result.get("fields")).isEmpty();
    }
}