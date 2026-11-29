package com.backendmcp.vaadin.generator;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class VaadinThemeGeneratorTest {
    @TempDir Path root;

    @Test
    void generateCreatesThemeFiles(@TempDir Path out) throws Exception {
        Files.createDirectories(root.resolve("vaadin"));
        VaadinThemeGenerator.GenerationResult r = VaadinThemeGenerator.generate(root.resolve("vaadin"), out);
        assertTrue(r.success, "errors=" + r.errors);
        assertTrue(r.errors.isEmpty());
        assertTrue(r.generatedFiles.size() >= 4);
        assertTrue(Files.exists(out.resolve("theme/AppThemeTokens.java")));
        assertTrue(Files.exists(out.resolve("theme/AppComponentStyles.java")));
        assertTrue(Files.exists(out.resolve("theme/AppTheme.java")));
        assertTrue(Files.exists(out.resolve("theme/AppDarkTheme.java")));
        String tokens = Files.readString(out.resolve("theme/AppThemeTokens.java"));
        assertTrue(tokens.contains("class AppThemeTokens"));
        assertTrue(tokens.contains("PRIMARY"));
        assertTrue(tokens.contains("apply(UI ui)"));
        String styles = Files.readString(out.resolve("theme/AppComponentStyles.java"));
        assertTrue(styles.contains("class AppComponentStyles"));
        assertTrue(styles.contains("primaryButton("));
        assertTrue(styles.contains("secondaryButton("));
        assertTrue(styles.contains("dangerButton("));
        assertTrue(styles.contains("surfaceCard("));
        assertTrue(styles.contains("elevationCard("));
        assertTrue(styles.contains("h1Heading("));
        assertTrue(styles.contains("h2Heading("));
        assertTrue(styles.contains("captionText("));
        assertTrue(styles.contains("textFieldInput("));
        assertTrue(styles.contains("contentPage("));
        assertTrue(styles.contains("elevation("));
        assertTrue(styles.contains("var(--app-shadow-sm)"));
        assertTrue(styles.contains("var(--app-shadow-md)"));
        assertTrue(styles.contains("var(--app-shadow-lg)"));
        String theme = Files.readString(out.resolve("theme/AppTheme.java"));
        assertTrue(theme.contains("@interface AppTheme") || theme.contains("class AppTheme"));
        assertTrue(theme.contains("@Theme"));
        assertTrue(theme.contains("Lumo"));
        String dark = Files.readString(out.resolve("theme/AppDarkTheme.java"));
        assertTrue(dark.contains("class AppDarkTheme"));
        assertTrue(dark.contains("apply(UI ui)"));
        assertTrue(dark.contains("--app-surface"));
    }

    @Test
    void generateNullOutputDirCreatesRelativeTheme() throws Exception {
        Path vaadinRoot = root.resolve("vaadin2");
        Files.createDirectories(vaadinRoot);
        VaadinThemeGenerator.GenerationResult r = VaadinThemeGenerator.generate(vaadinRoot, null);
        assertNotNull(r);
        assertNotNull(r.generatedFiles);
        assertNotNull(r.errors);
        // cleanup any relative dirs created in cwd
        Path rel = Path.of("theme");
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
        Files.createDirectories(out.resolve("theme"));
        VaadinThemeGenerator.GenerationResult r = VaadinThemeGenerator.generate(vaadinRoot, out);
        assertTrue(r.success, "errors="+r.errors);
        assertFalse(r.generatedFiles.isEmpty());
    }

    @Test
    void generatedFilesContainContent(@TempDir Path out) throws Exception {
        Path vaadinRoot = root.resolve("vaadin-content");
        Files.createDirectories(vaadinRoot);
        VaadinThemeGenerator.GenerationResult r = VaadinThemeGenerator.generate(vaadinRoot, out);
        assertTrue(r.success);
        for (String f : r.generatedFiles) {
            assertTrue(Files.exists(Path.of(f)));
            assertFalse(Files.readString(Path.of(f)).isBlank());
        }
    }

    @Test
    void resultFields() {
        VaadinThemeGenerator.GenerationResult r = new VaadinThemeGenerator.GenerationResult(true, java.util.List.of("a"), java.util.List.of());
        assertTrue(r.success);
        assertEquals(1, r.generatedFiles.size());
        assertTrue(r.errors.isEmpty());
    }
}
