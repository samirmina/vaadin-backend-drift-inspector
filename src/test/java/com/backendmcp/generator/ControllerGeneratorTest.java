package com.backendmcp.generator;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.Modifier;
import java.io.IOException;
import java.nio.file.Files;
import java.util.List;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ControllerGeneratorTest {

    @Test
    void testGeneratorHasPrivateConstructor() {
        java.lang.reflect.Constructor<?> ctor = ControllerGenerator.class.getDeclaredConstructors()[0];
        assertTrue(Modifier.isPrivate(ctor.getModifiers()));
    }

    @Test
    void testGenerateWithNoVaadinViewsReturnsSkipped(@TempDir Path backendRoot, @TempDir Path vaadinRoot, @TempDir Path outputDir) {
        ControllerGenerator.GenerationResult result = ControllerGenerator.generate(backendRoot, vaadinRoot, outputDir);

        assertTrue(result.success);
        assertTrue(result.errors.isEmpty());
        // Either generated files or skipped views should be present
        assertTrue(!result.generatedFiles.isEmpty() || !result.skippedViews.isEmpty());
    }

    @Test
    void testGenerateResultRecord() {
        ControllerGenerator.GenerationResult result = new ControllerGenerator.GenerationResult(
                true, List.of("file1.java"), List.of("skipped"), List.of("error")
        );

        assertTrue(result.success);
        assertEquals(1, result.generatedFiles.size());
        assertEquals(1, result.skippedViews.size());
        assertEquals(1, result.errors.size());
    }

    @Test
    void testGenerateWithExistingTestData() throws Exception {
        Path backendRoot = Path.of("/mnt/d/WSL/backend-mcp/test-data/backend");
        Path vaadinRoot = Path.of("/mnt/d/WSL/backend-mcp/test-data/vaadin");
        Path outputDir = Files.createTempDirectory("controller-test");
        ControllerGenerator.GenerationResult result = ControllerGenerator.generate(backendRoot, vaadinRoot, outputDir);
        assertTrue(result.success);
        assertTrue(result.errors.isEmpty());
    }
}
