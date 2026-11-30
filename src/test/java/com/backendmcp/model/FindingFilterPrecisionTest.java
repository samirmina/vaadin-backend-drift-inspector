package com.backendmcp.model;

import com.backendmcp.config.DriftInspectorConfig;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class FindingFilterPrecisionTest {

    @Test
    void defaultPrecisionIsInclusive() {
        DriftInspectorConfig config = new DriftInspectorConfig();
        assertEquals("INFO", config.precision.minSeverity);
        assertEquals("LOW", config.precision.minConfidence);
        assertTrue(config.precision.includeRuleIds.isEmpty());
        assertTrue(config.precision.excludeRuleIds.isEmpty());
        assertTrue(FindingFilter.include("INFO", "LOW", "ANY_RULE", config));
        assertTrue(FindingFilter.include("CRITICAL", "HIGH", "X", config));
    }

    @Test
    void minSeverityFiltersLowerSeverity() {
        DriftInspectorConfig config = new DriftInspectorConfig();
        config.precision.minSeverity = "HIGH";
        assertFalse(FindingFilter.include("MEDIUM", "HIGH", "R", config));
        assertFalse(FindingFilter.include("LOW", "HIGH", "R", config));
        assertTrue(FindingFilter.include("HIGH", "HIGH", "R", config));
        assertTrue(FindingFilter.include("CRITICAL", "HIGH", "R", config));
    }

    @Test
    void minConfidenceFiltersLowerConfidence() {
        DriftInspectorConfig config = new DriftInspectorConfig();
        config.precision.minConfidence = "MEDIUM";
        assertFalse(FindingFilter.include("HIGH", "LOW", "R", config));
        assertTrue(FindingFilter.include("HIGH", "MEDIUM", "R", config));
        assertTrue(FindingFilter.include("HIGH", "HIGH", "R", config));
    }

    @Test
    void includeAndExcludeRuleIdsApplied() {
        DriftInspectorConfig config = new DriftInspectorConfig();
        config.precision.includeRuleIds = List.of("KEEP_GOOD", "EXACT");
        config.precision.excludeRuleIds = List.of("KEEP_BAD");
        assertTrue(FindingFilter.include("HIGH", "HIGH", "EXACT", config));
        assertTrue(FindingFilter.include("HIGH", "HIGH", "KEEP_GOOD", config));
        assertFalse(FindingFilter.include("HIGH", "HIGH", "KEEP_BAD", config));
        assertFalse(FindingFilter.include("HIGH", "HIGH", "OTHER", config));
    }

    @Test
    void filterListPreservesDefaultBehavior() {
        DriftInspectorConfig config = new DriftInspectorConfig();
        List<String> items = List.of("a", "b");
        List<String> out = FindingFilter.filter(items, i -> "INFO", i -> "LOW", i -> "R", config);
        assertEquals(items, out);
    }

    @Test
    void nullConfigIsInclusive() {
        assertTrue(FindingFilter.include("INFO", "LOW", "R", null));
        List<String> items = List.of("a");
        assertSame(items, FindingFilter.filter(items, i -> "CRITICAL", i -> "HIGH", i -> "R", null));
    }
}
