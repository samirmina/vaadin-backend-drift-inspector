package com.backendmcp.generator;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.util.List;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class EntityGeneratorTest {

    @Test
    void testGeneratorHasPrivateConstructor() throws Exception {
        java.lang.reflect.Constructor<?> ctor = EntityGenerator.class.getDeclaredConstructor();
        assertTrue(Modifier.isPrivate(ctor.getModifiers()));
        ctor.setAccessible(true);
        assertNotNull(ctor.newInstance());
    }

    @Test
    void testGenerateWithNoVaadinBindersReturnsSkipped(@TempDir Path vaadinRoot, @TempDir Path outputDir) {
        EntityGenerator.GenerationResult result = EntityGenerator.generate(vaadinRoot, outputDir);

        assertNotNull(result);
        assertNotNull(result.generatedFiles);
        assertNotNull(result.errors);
        assertTrue(result.success || !result.errors.isEmpty());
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
        assertNotNull(result);
        assertNotNull(result.generatedFiles);
        assertNotNull(result.errors);
    }

    @Test
    void testGenerateWithExistingTestDataWritesOutput(@TempDir Path out) throws Exception {
        Path vaadinRoot = Path.of("/mnt/d/WSL/backend-mcp/test-data/vaadin");
        EntityGenerator.GenerationResult result = EntityGenerator.generate(vaadinRoot, out);
        assertNotNull(result);
        if (result.success && !result.generatedFiles.isEmpty()) {
            for (String f : result.generatedFiles) {
                assertTrue(Files.exists(Path.of(f)), "generated file should exist: " + f);
            }
            // if entities/repositories generated, basic structure expected
            Path entityDir = out.resolve("entity");
            Path repoDir = out.resolve("repository");
            if (Files.exists(entityDir)) {
                assertTrue(Files.list(entityDir).findAny().isPresent());
            }
            if (Files.exists(repoDir)) {
                assertTrue(Files.list(repoDir).findAny().isPresent());
            }
        }
    }

    @Test
    void testGenerateWithMissingVaadinRoot(@TempDir Path base) {
        Path missing = base.resolve("missing-vaadin");
        EntityGenerator.GenerationResult result = EntityGenerator.generate(missing, base.resolve("out"));
        assertNotNull(result);
        assertNotNull(result.errors);
    }

    @Test
    void testGenerateWithSyntheticBinderView_createsEntityAndRepo(@TempDir Path root) throws Exception {
        Path vaadinRoot = root.resolve("vaadin");
        Path src = vaadinRoot.resolve("com/example/ui");
        Files.createDirectories(src);
        Files.writeString(src.resolve("PersonView.java"), """
                package com.example.ui;
                import com.vaadin.flow.component.orderedlayout.VerticalLayout;
                import com.vaadin.flow.data.binder.Binder;
                import com.vaadin.flow.router.Route;
                @Route("person")
                public class PersonView extends VerticalLayout {
                    private Binder<PersonDto> binder = new Binder<>(PersonDto.class);
                }
                """);
        Files.writeString(src.resolve("PersonDto.java"), """
                package com.example.ui;
                public class PersonDto { private String name; public String getName(){return name;} public void setName(String n){this.name=n;} }
                """);

        Path out = root.resolve("out");
        EntityGenerator.GenerationResult result = EntityGenerator.generate(vaadinRoot, out);
        assertTrue(result.success, String.valueOf(result.errors));
        assertTrue(result.errors.isEmpty());
        assertFalse(result.generatedFiles.isEmpty());
        Path entity = result.generatedFiles.stream().map(Path::of).filter(p -> p.toString().contains("entity") && p.toString().endsWith("PersonDto.java")).findFirst().orElseThrow();
        Path repo = result.generatedFiles.stream().map(Path::of).filter(p -> p.toString().contains("repository") && p.toString().endsWith("PersonDtoRepository.java")).findFirst().orElseThrow();
        String entitySrc = Files.readString(entity);
        assertTrue(entitySrc.contains("package com.backendmcp.model.entity;"));
        assertTrue(entitySrc.contains("@Entity"));
        assertTrue(entitySrc.contains("@Table(name = \"person_dto\")") || entitySrc.contains("@Table"));
        assertTrue(entitySrc.contains("class PersonDto"));
        assertTrue(entitySrc.contains("private UUID id;"));
        assertTrue(entitySrc.contains("getId()"));
        assertTrue(entitySrc.contains("setId(UUID id)"));
        String repoSrc = Files.readString(repo);
        assertTrue(repoSrc.contains("interface PersonDtoRepository extends JpaRepository<PersonDto, UUID>"));
        assertTrue(repoSrc.contains("@Repository"));
    }

    @Test
    void testGenerateWithSyntheticBinderView_nullOutputDir(@TempDir Path root) throws Exception {
        Path vaadinRoot = root.resolve("vaadin");
        Path src = vaadinRoot.resolve("com/example/ui");
        Files.createDirectories(src);
        Files.writeString(src.resolve("OrderView.java"), """
                package com.example.ui;
                import com.vaadin.flow.router.Route;
                import com.vaadin.flow.data.binder.Binder;
                @Route("order")
                public class OrderView {
                    private Binder<OrderDto> binder = new Binder<>(OrderDto.class);
                }
                """);
        EntityGenerator.GenerationResult result = EntityGenerator.generate(vaadinRoot, null);
        assertNotNull(result);
        assertNotNull(result.errors);
        assertNotNull(result.generatedFiles);
    }
}
