package com.backendmcp.generator;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.util.List;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class OpenApiGeneratorTest {

    @Test
    void testGeneratorHasPrivateConstructor() throws Exception {
        java.lang.reflect.Constructor<?> ctor = OpenApiGenerator.class.getDeclaredConstructor();
        assertTrue(Modifier.isPrivate(ctor.getModifiers()));
        ctor.setAccessible(true);
        assertNotNull(ctor.newInstance());
    }

    @Test
    void testGenerateWithExistingTestData() throws Exception {
        Path backendRoot = Path.of("test-data/backend").toAbsolutePath().normalize();
        Path outputFile = Files.createTempFile("openapi", ".yaml");
        OpenApiGenerator.GenerationResult result = OpenApiGenerator.generate(backendRoot, outputFile);
        assertNotNull(result);
        assertNotNull(result.errors);
        assertTrue(Files.exists(outputFile));
        String yaml = Files.readString(outputFile);
        assertTrue(yaml.contains("openapi: 3.0.3"));
        assertTrue(yaml.contains("paths:"));
        assertTrue(yaml.contains("components:"));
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
        Path backendRoot = Path.of("test-data/backend").toAbsolutePath().normalize();
        OpenApiGenerator.GenerationResult result = OpenApiGenerator.generate(backendRoot, null);
        assertTrue(result.success);
        assertNotNull(result.outputFile);
    }

    @Test
    void testGenerateWithEmptyBackend(@TempDir Path emptyBackend, @TempDir Path outDir) throws Exception {
        Path out = outDir.resolve("openapi.yaml");
        OpenApiGenerator.GenerationResult result = OpenApiGenerator.generate(emptyBackend, out);
        assertNotNull(result);
        assertNotNull(result.errors);
        if (result.success) {
            assertTrue(Files.exists(out));
            String yaml = Files.readString(out);
            assertTrue(yaml.contains("openapi: 3.0.3"));
            assertTrue(yaml.contains("paths:"));
            assertTrue(yaml.contains("components:"));
            assertEquals(0, result.endpointCount);
        }
    }

    @Test
    void testGenerateWithMissingBackend(@TempDir Path base) throws Exception {
        Path missing = base.resolve("missing-backend");
        Path out = base.resolve("out.yaml");
        OpenApiGenerator.GenerationResult result = OpenApiGenerator.generate(missing, out);
        assertNotNull(result);
        assertNotNull(result.errors);
    }

    @Test
    void generateWithSyntheticControllerWritesSpec(@TempDir Path root) throws Exception {
        Path backendRoot = root.resolve("backend/src/main/java");
        Files.createDirectories(backendRoot.resolve("com/example/api"));
        Files.writeString(backendRoot.resolve("com/example/api/UserController.java"), """
                package com.example.api;
                import org.springframework.web.bind.annotation.*;
                @RestController
                @RequestMapping("/users")
                public class UserController {
                    @GetMapping("/{id}")
                    public String get(@PathVariable String id){ return id; }
                    @PostMapping
                    public Integer create(@RequestBody String body){ return 1; }
                }
                """);
        Path out = root.resolve("openapi.yaml");
        OpenApiGenerator.GenerationResult result = OpenApiGenerator.generate(backendRoot, out);
        assertTrue(result.success, String.valueOf(result.errors));
        assertTrue(result.errors.isEmpty());
        assertTrue(result.endpointCount >= 2);
        assertEquals(out.toString(), result.outputFile);
        String yaml = Files.readString(out);
        assertTrue(yaml.contains("openapi: 3.0.3"));
        assertTrue(yaml.contains("title: Auto-generated API"));
        assertTrue(yaml.contains("/users"));
        assertTrue(yaml.contains("responses:"));
        assertTrue(yaml.contains("components:"));
    }
}
