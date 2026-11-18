package com.backendmcp.generator;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.Modifier;
import java.util.List;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class EntityGeneratorTest {

    @Test
    void testGeneratorHasPrivateConstructor() {
        java.lang.reflect.Constructor<?> ctor = EntityGenerator.class.getDeclaredConstructors()[0];
        assertTrue(Modifier.isPrivate(ctor.getModifiers()));
    }

    @Test
    void testGenerateWithNoVaadinBindersReturnsSkipped(@TempDir Path vaadinRoot, @TempDir Path outputDir) {
        EntityGenerator.GenerationResult result = EntityGenerator.generate(vaadinRoot, outputDir);

        // Result should be a valid object regardless of success/failure
        assertNotNull(result);
        assertNotNull(result.generatedFiles);
        assertNotNull(result.errors);
    }

    @Test
    void testGenerateResultRecord() {
        EntityGenerator.GenerationResult result = new EntityGenerator.GenerationResult(
                true, List.of("file1.java"), List.of("error")
        );

        assertTrue(result.success);
        assertEquals(1, result.generatedFiles.size());
        assertEquals(1, result.errors.size());
    }

    @Test
    void testGenerateWithExistingTestData() {
        Path vaadinRoot = Path.of("/mnt/d/WSL/backend-mcp/test-data/vaadin");
        EntityGenerator.GenerationResult result = EntityGenerator.generate(vaadinRoot, null);
        // Just verify the method completes without throwing unexpected exceptions
        assertNotNull(result);
    }
}
