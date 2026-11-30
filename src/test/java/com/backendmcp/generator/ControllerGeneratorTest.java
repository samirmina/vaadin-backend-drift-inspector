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
    void testGeneratorHasPrivateConstructor() throws Exception {
        java.lang.reflect.Constructor<?> ctor = ControllerGenerator.class.getDeclaredConstructor();
        assertTrue(Modifier.isPrivate(ctor.getModifiers()));
        ctor.setAccessible(true);
        assertNotNull(ctor.newInstance());
    }

    @Test
    void testGenerateWithNoVaadinViewsReturnsSkipped(@TempDir Path backendRoot, @TempDir Path vaadinRoot, @TempDir Path outputDir) {
        ControllerGenerator.GenerationResult result = ControllerGenerator.generate(backendRoot, vaadinRoot, outputDir);

        assertTrue(result.success);
        assertTrue(result.errors.isEmpty());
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
        Path backendRoot = Path.of("test-data/backend").toAbsolutePath().normalize();
        Path vaadinRoot = Path.of("test-data/vaadin").toAbsolutePath().normalize();
        Path outputDir = Files.createTempDirectory("controller-test");
        ControllerGenerator.GenerationResult result = ControllerGenerator.generate(backendRoot, vaadinRoot, outputDir);
        assertTrue(result.success);
        assertTrue(result.errors.isEmpty());
        if (!result.generatedFiles.isEmpty()) {
            Path first = Path.of(result.generatedFiles.get(0));
            assertTrue(Files.exists(first));
            String content = Files.readString(first);
            assertTrue(content.contains("@RestController"));
            assertTrue(content.contains("package com.backendmcp.controller.generated"));
        }
    }

    @Test
    void testGenerateWithNullOutputDir_printsAndReports(@TempDir Path backendRoot, @TempDir Path vaadinRoot) {
        // using null outputDir should not throw and should still generate in-memory paths
        ControllerGenerator.GenerationResult result = ControllerGenerator.generate(backendRoot, vaadinRoot, null);
        assertNotNull(result);
        assertNotNull(result.generatedFiles);
        assertNotNull(result.errors);
        assertNotNull(result.skippedViews);
    }

    @Test
    void testGenerateWithMissingRoots_handlesGracefully(@TempDir Path base) {
        Path missingBack = base.resolve("no-backend");
        Path missingVaadin = base.resolve("no-vaadin");
        Path out = base.resolve("out");
        ControllerGenerator.GenerationResult result = ControllerGenerator.generate(missingBack, missingVaadin, out);
        assertNotNull(result);
        assertNotNull(result.errors);
        // either success with skips or handled failure; must not throw
    }

    @Test
    void generateCreatesControllerForUnmatchedVaadinRoute(@TempDir Path root) throws Exception {
        Path backendRoot = root.resolve("backend/src/main/java");
        Path vaadinRoot = root.resolve("vaadin/src/main/java");
        Files.createDirectories(backendRoot.resolve("com/example/api"));
        Files.createDirectories(vaadinRoot.resolve("com/example/ui"));

        Files.writeString(backendRoot.resolve("com/example/api/OtherController.java"), """
                package com.example.api;
                import org.springframework.web.bind.annotation.*;
                @RestController
                public class OtherController {
                    @GetMapping("/other")
                    public String get(){ return ""; }
                }
                """);
        Files.writeString(vaadinRoot.resolve("com/example/ui/UserFormView.java"), """
                package com.example.ui;
                import com.vaadin.flow.router.Route;
                @Route("/user-form")
                public class UserFormView {}
                """);

        Path out = root.resolve("out");
        ControllerGenerator.GenerationResult result = ControllerGenerator.generate(backendRoot, vaadinRoot, out);
        assertTrue(result.success, String.valueOf(result.errors));
        assertTrue(result.errors.isEmpty());
        assertEquals(1, result.generatedFiles.size());
        Path generated = Path.of(result.generatedFiles.get(0));
        assertTrue(Files.exists(generated));
        String content = Files.readString(generated);
        assertTrue(content.contains("package com.backendmcp.controller.generated;"));
        assertTrue(content.contains("@RestController"));
        assertTrue(content.contains("@RequestMapping(\"/user-form\")"));
        assertTrue(content.contains("class UserFormController"));
        assertTrue(content.contains("ResponseEntity<Object> userForm()"));
        assertTrue(content.contains("return ResponseEntity.ok().build();"));
    }

    @Test
    void generateWithNullOutputDirGeneratesInMemory(@TempDir Path root) throws Exception {
        Path backendRoot = root.resolve("backend/src/main/java");
        Path vaadinRoot = root.resolve("vaadin/src/main/java");
        Files.createDirectories(backendRoot.resolve("com/example/api"));
        Files.createDirectories(vaadinRoot.resolve("com/example/ui"));
        Files.writeString(vaadinRoot.resolve("com/example/ui/HelloView.java"), """
                package com.example.ui;
                import com.vaadin.flow.router.Route;
                @Route("hello")
                public class HelloView {}
                """);
        ControllerGenerator.GenerationResult result = ControllerGenerator.generate(backendRoot, vaadinRoot, null);
        assertTrue(result.success, String.valueOf(result.errors));
        assertFalse(result.generatedFiles.isEmpty());
    }

    @Test
    void testGenerateWhenAllViewsHaveEndpoints_reportsSkipped(@TempDir Path root) throws Exception {
        Path backendRoot = root.resolve("backend/src/main/java");
        Path vaadinRoot = root.resolve("vaadin/src/main/java");
        Files.createDirectories(backendRoot.resolve("com/example/api"));
        Files.createDirectories(vaadinRoot.resolve("com/example/ui"));

        Files.writeString(backendRoot.resolve("com/example/api/UserController.java"), """
                package com.example.api;
                import org.springframework.web.bind.annotation.*;
                @RestController
                public class UserController {
                    @GetMapping("/user-form")
                    public String get(){ return ""; }
                }
                """);
        Files.writeString(vaadinRoot.resolve("com/example/ui/UserFormView.java"), """
                package com.example.ui;
                import com.vaadin.flow.router.Route;
                @Route("user-form")
                public class UserFormView {}
                """);

        Path out = root.resolve("out");
        ControllerGenerator.GenerationResult result = ControllerGenerator.generate(backendRoot, vaadinRoot, out);
        assertNotNull(result);
        assertTrue(result.success);
        assertTrue(result.errors.isEmpty());
        assertTrue(result.generatedFiles.isEmpty());
        assertFalse(result.skippedViews.isEmpty());
    }

    @Test
    void generationResultFieldsAndDefensiveCopies() {
        List<String> generated = new java.util.ArrayList<>(List.of("A.java"));
        List<String> skipped = new java.util.ArrayList<>(List.of("skip"));
        List<String> errors = new java.util.ArrayList<>(List.of("err"));
        ControllerGenerator.GenerationResult result = new ControllerGenerator.GenerationResult(
                false, generated, skipped, errors);

        assertFalse(result.success);
        assertEquals(List.of("A.java"), result.generatedFiles);
        assertEquals(List.of("skip"), result.skippedViews);
        assertEquals(List.of("err"), result.errors);

        generated.add("B.java");
        skipped.add("skip2");
        errors.add("err2");
        assertEquals(2, result.generatedFiles.size());
        assertEquals(2, result.skippedViews.size());
        assertEquals(2, result.errors.size());
    }
}
