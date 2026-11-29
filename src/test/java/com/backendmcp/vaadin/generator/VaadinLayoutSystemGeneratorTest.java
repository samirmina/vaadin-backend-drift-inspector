package com.backendmcp.vaadin.generator;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class VaadinLayoutSystemGeneratorTest {
    @TempDir Path root;

    @Test
    void generateCreatesLayoutFiles(@TempDir Path out) throws Exception {
        Files.createDirectories(root.resolve("vaadin"));
        VaadinLayoutSystemGenerator.GenerationResult r = VaadinLayoutSystemGenerator.generate(root.resolve("vaadin"), out);
        assertTrue(r.success, "errors=" + r.errors);
        assertTrue(r.errors.isEmpty());
        assertTrue(r.generatedFiles.size() >= 6);
        for (String name : java.util.List.of("AppLayout.java","PageContainer.java","SectionCard.java","DataTable.java","FormPanel.java","ModalDialog.java")) {
            assertTrue(Files.exists(out.resolve("layout").resolve(name)), name);
            String c = Files.readString(out.resolve("layout").resolve(name));
            assertTrue(c.contains("class " + name.replace(".java","")) || c.contains(name.replace(".java","")), name);
        }
        String appLayout = Files.readString(out.resolve("layout/AppLayout.java"));
        assertTrue(appLayout.contains("extends AppLayout"));
        assertTrue(appLayout.contains("DrawerToggle"));
        assertTrue(appLayout.contains("AppThemeTokens.apply"));
        String page = Files.readString(out.resolve("layout/PageContainer.java"));
        assertTrue(page.contains("PageContainer"));
        String card = Files.readString(out.resolve("layout/SectionCard.java"));
        assertTrue(card.contains("SectionCard"));
        String table = Files.readString(out.resolve("layout/DataTable.java"));
        assertTrue(table.contains("DataTable"));
        String form = Files.readString(out.resolve("layout/FormPanel.java"));
        assertTrue(form.contains("FormPanel"));
        String modal = Files.readString(out.resolve("layout/ModalDialog.java"));
        assertTrue(modal.contains("ModalDialog"));
    }

    @Test
    void generateNullOutputDirHandled() throws Exception {
        Path vaadinRoot = root.resolve("vaadin2");
        Files.createDirectories(vaadinRoot);
        VaadinLayoutSystemGenerator.GenerationResult r = VaadinLayoutSystemGenerator.generate(vaadinRoot, null);
        assertNotNull(r);
        assertNotNull(r.generatedFiles);
        assertNotNull(r.errors);
        Path rel = Path.of("layout");
        if (Files.exists(rel)) {
            try (var walk = Files.walk(rel)) {
                for (Path p : walk.sorted(java.util.Comparator.reverseOrder()).toList()) {
                    Path moved = p.resolveSibling(p.getFileName().toString() + ".deleted." + System.nanoTime());
                    try { Files.move(p, moved); } catch (Exception ignored) {}
                }
            } catch (Exception ignored) {}
        }
    }


    @Test
    void generateExistingOutputDir(@TempDir Path out) throws Exception {
        Path vaadinRoot = root.resolve("vaadin-existing");
        Files.createDirectories(vaadinRoot);
        Files.createDirectories(out.resolve("layout"));
        VaadinLayoutSystemGenerator.GenerationResult r = VaadinLayoutSystemGenerator.generate(vaadinRoot, out);
        assertTrue(r.success, "errors="+r.errors);
        assertFalse(r.generatedFiles.isEmpty());
    }

    @Test
    void resultFields() {
        VaadinLayoutSystemGenerator.GenerationResult r = new VaadinLayoutSystemGenerator.GenerationResult(false, java.util.List.of(), java.util.List.of("e"));
        assertFalse(r.success);
        assertTrue(r.generatedFiles.isEmpty());
        assertEquals(1, r.errors.size());
    }
}
