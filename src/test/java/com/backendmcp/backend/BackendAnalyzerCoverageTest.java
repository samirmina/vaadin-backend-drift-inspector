package com.backendmcp.backend;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BackendAnalyzerCoverageTest {

    @Test
    void handleJarTypeSolverIOException_shouldNotThrow(@TempDir Path tempDir) throws Exception {
        BackendAnalyzer analyzer = new BackendAnalyzer(tempDir);
        
        Path invalidJar = tempDir.resolve("invalid.jar");
        Files.writeString(invalidJar, "not a valid jar");
        
        assertDoesNotThrow(() -> analyzer.handleJarTypeSolver(invalidJar, new com.github.javaparser.symbolsolver.resolution.typesolvers.CombinedTypeSolver()));
    }

    @Test
    void handleBuildTypeSolverIOException_shouldNotThrow(@TempDir Path tempDir) throws Exception {
        BackendAnalyzer analyzer = new BackendAnalyzer(tempDir);
        
        assertDoesNotThrow(() -> analyzer.handleBuildTypeSolverIOException(new IOException("test")));
    }

    @Test
    void handleAnalyzeFileException_shouldNotThrow(@TempDir Path tempDir) throws Exception {
        BackendAnalyzer analyzer = new BackendAnalyzer(tempDir);
        
        assertDoesNotThrow(() -> analyzer.handleAnalyzeFileException(new Exception("parse error")));
    }

    @Test
    void handleResolveTypeFallbackException_shouldReturnASTResolution(@TempDir Path tempDir) throws Exception {
        BackendAnalyzer analyzer = new BackendAnalyzer(tempDir);
        
        Path testFile = tempDir.resolve("TestClass.java");
        Files.writeString(testFile, """
            package com.example;
            public class TestClass {}
            """);
        
        com.github.javaparser.JavaParser parser = new com.github.javaparser.JavaParser();
        com.github.javaparser.ast.CompilationUnit cu = parser.parse(testFile).getResult().orElseThrow();
        com.github.javaparser.ast.body.ClassOrInterfaceDeclaration clazz = cu.getClassByName("TestClass").orElseThrow();
        com.github.javaparser.ast.type.ClassOrInterfaceType type = new com.github.javaparser.ast.type.ClassOrInterfaceType(null, "UnknownType");
        
        String result = analyzer.handleResolveTypeFallbackException(new Exception("resolution failed"), type, clazz);
        
        assertEquals("UnknownType", result);
    }

    @Test
    void handleResolveTypeWithGenericsException_shouldNotThrow(@TempDir Path tempDir) throws Exception {
        BackendAnalyzer analyzer = new BackendAnalyzer(tempDir);
        
        assertDoesNotThrow(() -> analyzer.handleResolveTypeWithGenericsException(new Exception("resolution failed")));
    }

    @Test
    void analyze_withInvalidJavaFile_shouldNotThrowAndSkipFile(@TempDir Path tempDir) throws Exception {
        Path invalidFile = tempDir.resolve("Invalid.java");
        Files.writeString(invalidFile, "public class Invalid { this is not valid java }");
        
        BackendAnalyzer analyzer = new BackendAnalyzer(tempDir);
        BackendModel model = analyzer.analyze(tempDir);
        
        assertNotNull(model);
    }

    @Test
    void analyze_withEmptyDirectory_shouldReturnEmptyModel(@TempDir Path tempDir) throws Exception {
        BackendAnalyzer analyzer = new BackendAnalyzer(tempDir);
        BackendModel model = analyzer.analyze(tempDir);
        
        assertNotNull(model);
        assertTrue(model.endpoints().isEmpty());
        assertTrue(model.serviceMethods().isEmpty());
        assertTrue(model.entityFields().isEmpty());
        assertTrue(model.dtos().isEmpty());
        assertTrue(model.enums().isEmpty());
    }

    @Test
    void analyze_withControllerAndServiceInSameFile_shouldDetectBoth(@TempDir Path tempDir) throws Exception {
        String javaCode = """
            package com.example;
            
            import org.springframework.web.bind.annotation.*;
            import org.springframework.stereotype.Service;
            import java.util.List;
            
            @RestController
            @RequestMapping("/api/test")
            public class TestController {
                @GetMapping
                public List<String> getAll() { return List.of(); }
            }
            
            @Service
            class TestService {
                public String process() { return "done"; }
            }
            """;
        
        Path testFile = tempDir.resolve("Combined.java");
        Files.writeString(testFile, javaCode);
        
        BackendAnalyzer analyzer = new BackendAnalyzer(tempDir);
        BackendModel model = analyzer.analyze(tempDir);
        
        assertEquals(1, model.endpoints().size());
        assertEquals(1, model.serviceMethods().size());
    }

    @Test
    void analyze_withGenericTypes_shouldResolveTypeArguments(@TempDir Path tempDir) throws Exception {
        String javaCode = """
            package com.example;
            
            import org.springframework.web.bind.annotation.*;
            import java.util.List;
            import java.util.Map;
            
            @RestController
            @RequestMapping("/api/generic")
            public class GenericController {
                @GetMapping("/list")
                public List<String> getList() { return List.of(); }
                
                @GetMapping("/map")
                public Map<String, Integer> getMap() { return Map.of(); }
            }
            """;
        
        Path testFile = tempDir.resolve("GenericController.java");
        Files.writeString(testFile, javaCode);
        
        BackendAnalyzer analyzer = new BackendAnalyzer(tempDir);
        BackendModel model = analyzer.analyze(tempDir);
        
        assertEquals(2, model.endpoints().size());
        assertTrue(model.endpoints().stream().anyMatch(e -> e.returnType().contains("List")));
        assertTrue(model.endpoints().stream().anyMatch(e -> e.returnType().contains("Map")));
    }

    @Test
    void analyze_withEnum_shouldDetectEnumValues(@TempDir Path tempDir) throws Exception {
        String enumCode = """
            package com.example;
            
            public enum Status {
                ACTIVE, INACTIVE, PENDING
            }
            """;
        
        Path testFile = tempDir.resolve("Status.java");
        Files.writeString(testFile, enumCode);
        
        BackendAnalyzer analyzer = new BackendAnalyzer(tempDir);
        BackendModel model = analyzer.analyze(tempDir);
        
        assertEquals(1, model.enums().size());
        assertEquals(3, model.enums().get(0).values().size());
        assertTrue(model.enums().get(0).values().containsAll(List.of("ACTIVE", "INACTIVE", "PENDING")));
    }
}