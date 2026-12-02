package com.backendmcp.vaadin.generator;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class GeneratorResultSchemaV2Test {
    @Test void themeResultSchemaV2() {
        VaadinThemeGenerator.GenerationResult r = new VaadinThemeGenerator.GenerationResult(true, List.of("a.java"), List.of());
        assertEquals("2.0", r.schemaVersion());
        assertTrue(r.toSummary().contains("Schema Version: 2.0"));
        assertEquals(1, r.generatedFiles().size());
    }
    @Test void layoutResultSchemaV2() {
        VaadinLayoutSystemGenerator.GenerationResult r = new VaadinLayoutSystemGenerator.GenerationResult(" ", false, null, null);
        assertEquals("2.0", r.schemaVersion());
        assertEquals(List.of(), r.generatedFiles());
        assertEquals(List.of(), r.errors());
    }
    @Test void componentResultSchemaV2() {
        VaadinComponentGenerator.GenerationResult r = new VaadinComponentGenerator.GenerationResult(false, List.of(), List.of("err"));
        assertFalse(r.success());
        assertTrue(r.toSummary().contains("Errors: 1"));
    }
    @Test void navigationResultSchemaV2() {
        VaadinNavigationGenerator.GenerationResult r = new VaadinNavigationGenerator.GenerationResult(true, List.of("x"), List.of());
        assertEquals("2.0", r.schemaVersion());
    }
    @Test void accessibilityResultSchemaV2() {
        VaadinAccessibilityFixer.GenerationResult r = new VaadinAccessibilityFixer.GenerationResult(true, List.of(), List.of());
        assertEquals("2.0", r.schemaVersion());
    }
    @Test void responsiveResultSchemaV2() {
        VaadinResponsiveSystemGenerator.GenerationResult r = new VaadinResponsiveSystemGenerator.GenerationResult(true, List.of(), List.of());
        assertEquals("2.0", r.schemaVersion());
    }
}
