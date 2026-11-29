package com.backendmcp.vaadin.generator;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class VaadinResponsiveSystemGeneratorTest {
    @TempDir Path root;

    @Test
    void generateCreatesResponsiveFiles(@TempDir Path out) throws Exception {
        Files.createDirectories(root.resolve("vaadin"));
        VaadinResponsiveSystemGenerator.GenerationResult r = VaadinResponsiveSystemGenerator.generate(root.resolve("vaadin"), out);
        assertTrue(r.success, "errors=" + r.errors);
        assertTrue(r.errors.isEmpty());
        assertTrue(r.generatedFiles.size() >= 4);
        for (String name : java.util.List.of("ResponsiveLayout.java","BreakpointAwareComponent.java","MobileFirstLayout.java","BreakpointService.java")) {
            assertTrue(Files.exists(out.resolve("responsive").resolve(name)), name);
            String c = Files.readString(out.resolve("responsive").resolve(name));
            assertFalse(c.isBlank(), name);
        }
        String rl = Files.readString(out.resolve("responsive/ResponsiveLayout.java"));
        assertTrue(rl.contains("class ResponsiveLayout"));
        assertTrue(rl.contains("Breakpoint"));
        assertTrue(rl.contains("setMobileContent"));
        assertTrue(rl.contains("setDesktopContent"));
        assertTrue(rl.contains("BreakpointService"));
        String ba = Files.readString(out.resolve("responsive/BreakpointAwareComponent.java"));
        assertTrue(ba.contains("BreakpointAwareComponent"));
        String mf = Files.readString(out.resolve("responsive/MobileFirstLayout.java"));
        assertTrue(mf.contains("MobileFirstLayout"));
        String bs = Files.readString(out.resolve("responsive/BreakpointService.java"));
        assertTrue(bs.contains("BreakpointService"));
    }

    @Test
    void generateNullOutputDirHandled() throws Exception {
        Path vaadinRoot = root.resolve("vaadin2");
        Files.createDirectories(vaadinRoot);
        VaadinResponsiveSystemGenerator.GenerationResult r = VaadinResponsiveSystemGenerator.generate(vaadinRoot, null);
        assertNotNull(r);
        assertNotNull(r.generatedFiles);
        assertNotNull(r.errors);
        Path rel = Path.of("responsive");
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
        Files.createDirectories(out.resolve("responsive"));
        VaadinResponsiveSystemGenerator.GenerationResult r = VaadinResponsiveSystemGenerator.generate(vaadinRoot, out);
        assertTrue(r.success, "errors="+r.errors);
        assertFalse(r.generatedFiles.isEmpty());
    }

    @Test
    void resultFields() {
        VaadinResponsiveSystemGenerator.GenerationResult r = new VaadinResponsiveSystemGenerator.GenerationResult(true, java.util.List.of("x"), java.util.List.of());
        assertTrue(r.success);
        assertEquals("x", r.generatedFiles.get(0));
    }
}
