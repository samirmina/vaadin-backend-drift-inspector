package com.backendmcp.generator;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.Modifier;
import java.io.IOException;
import java.util.List;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class OpenApiGeneratorTest {

    @Test
    void testGeneratorHasPrivateConstructor() {
        java.lang.reflect.Constructor<?> ctor = OpenApiGenerator.class.getDeclaredConstructors()[0];
        assertTrue(Modifier.isPrivate(ctor.getModifiers()));
    }

    @Test
    void testGenerateWithExistingTestData() throws Exception {
        Path backendRoot = Path.of("/mnt/d/WSL/backend-mcp/test-data/backend");
        Path outputFile = java.nio.file.Files.createTempFile("openapi", ".yaml");
        OpenApiGenerator.GenerationResult result = OpenApiGenerator.generate(backendRoot, outputFile);
        assertNotNull(result);
        assertNotNull(result.errors);
    }

    @Test
    void testGenerateResultRecord() {
        OpenApiGenerator.GenerationResult result = new OpenApiGenerator.GenerationResult(
                true, "/tmp/output.yaml", 5, List.of("error1")
        );

        assertTrue(result.success);
        assertEquals("/tmp/output.yaml", result.outputFile);
        assertEquals(5, result.endpointCount);
        assertEquals(1, result.errors.size());
    }

    @Test
    void testGenerateWithNullOutputFile() {
        Path backendRoot = Path.of("/mnt/d/WSL/backend-mcp/test-data/backend");
        OpenApiGenerator.GenerationResult result = OpenApiGenerator.generate(backendRoot, null);
        assertTrue(result.success);
    }
}
