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
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;

class BackendAnalyzerExtendedCoverageTest {

    @Test
    void shouldCreateBackendAnalyzer(@TempDir Path tempDir) {
        BackendAnalyzer analyzer = new BackendAnalyzer(tempDir);
        assertThat(analyzer).isNotNull();
    }

    @Test
    void handleJarTypeSolverIOException_shouldNotThrow(@TempDir Path tempDir) throws Exception {
        BackendAnalyzer analyzer = new BackendAnalyzer(tempDir);
        
        Path invalidJar = tempDir.resolve("invalid.jar");
        Files.writeString(invalidJar, "not a valid jar");
        
        CombinedTypeSolver combined = new CombinedTypeSolver();
        combined.add(new ReflectionTypeSolver());
        
        assertThatCode(() -> analyzer.handleJarTypeSolver(invalidJar, combined))
            .doesNotThrowAnyException();
    }

    @Test
    void handleJarTypeSolverIOException_withNullException_shouldNotThrow(@TempDir Path tempDir) throws Exception {
        BackendAnalyzer analyzer = new BackendAnalyzer(tempDir);
        
        CombinedTypeSolver combined = new CombinedTypeSolver();
        combined.add(new ReflectionTypeSolver());
        
        Path validJar = tempDir.resolve("test.jar");
        Files.writeString(validJar, "not a real jar");
        
        assertThatCode(() -> analyzer.handleJarTypeSolver(validJar, combined))
            .doesNotThrowAnyException();
    }

    @Test
    void handleBuildTypeSolverIOException_shouldNotThrow(@TempDir Path tempDir) throws Exception {
        BackendAnalyzer analyzer = new BackendAnalyzer(tempDir);
        
        assertThatCode(() -> analyzer.handleBuildTypeSolverIOException(new IOException("test")))
            .doesNotThrowAnyException();
    }

    @Test
    void handleAnalyzeFileException_shouldNotThrow(@TempDir Path tempDir) throws Exception {
        BackendAnalyzer analyzer = new BackendAnalyzer(tempDir);
        
        assertThatCode(() -> analyzer.handleAnalyzeFileException(new Exception("parse error")))
            .doesNotThrowAnyException();
    }

    @Test
    void handleResolveTypeFallbackException_shouldReturnASTResolution(@TempDir Path tempDir) throws Exception {
        BackendAnalyzer analyzer = new BackendAnalyzer(tempDir);
        
        Path testFile = tempDir.resolve("TestClass.java");
        Files.writeString(testFile, """
            package com.example;
            public class TestClass {}
            """);
        
        JavaParser parser = new JavaParser();
        CompilationUnit cu = parser.parse(testFile).getResult().orElseThrow();
        ClassOrInterfaceDeclaration clazz = cu.getClassByName("TestClass").orElseThrow();
        ClassOrInterfaceType type = new ClassOrInterfaceType(null, "UnknownType");
        
        String result = analyzer.handleResolveTypeFallbackException(new Exception("resolution failed"), type, clazz);
        
        assertThat(result).isEqualTo("UnknownType");
    }

    @Test
    void handleResolveTypeWithGenericsException_shouldNotThrow(@TempDir Path tempDir) throws Exception {
        BackendAnalyzer analyzer = new BackendAnalyzer(tempDir);
        
        assertThatCode(() -> analyzer.handleResolveTypeWithGenericsException(new Exception("resolution failed")))
            .doesNotThrowAnyException();
    }
}