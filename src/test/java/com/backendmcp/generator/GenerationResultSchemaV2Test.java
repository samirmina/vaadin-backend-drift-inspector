package com.backendmcp.generator;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class GenerationResultSchemaV2Test {
    @Test
    void defaultsAndSummary() {
        ControllerGenerator.GenerationResult r = new ControllerGenerator.GenerationResult(true, List.of("A.java"), List.of(), List.of());
        assertEquals("2.0", r.schemaVersion);
        assertEquals("2.0", r.schemaVersion());
        assertTrue(r.toSummary().contains("schemaVersion=2.0"));
        assertTrue(r.toSummary().contains("success=true"));
    }

    @Test
    void nullNormalizationPreservesLegacyBehaviorForNullLists() {
        ControllerGenerator.GenerationResult r = new ControllerGenerator.GenerationResult(" ", false, null, null, null);
        assertEquals("2.0", r.schemaVersion());
        assertNotNull(r.generatedFiles);
        assertNotNull(r.skippedViews);
        assertNotNull(r.errors);
    }
}
