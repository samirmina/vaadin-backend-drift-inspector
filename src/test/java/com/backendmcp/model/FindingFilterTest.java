package com.backendmcp.model;

import com.backendmcp.config.DriftInspectorConfig;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FindingFilterTest {

    record Item(String severity, String confidence, String ruleId) {}

    @Test
    void defaultsIncludeAllFindings() {
        DriftInspectorConfig cfg = new DriftInspectorConfig();
        List<Item> items = List.of(
                new Item("INFO", "LOW", "R1"),
                new Item("CRITICAL", "HIGH", "R2"));
        List<Item> filtered = FindingFilter.filter(items, Item::severity, Item::confidence, Item::ruleId, cfg);
        assertEquals(items, filtered);
    }

    @Test
    void minSeverityAndConfidenceFilter() {
        DriftInspectorConfig cfg = new DriftInspectorConfig();
        cfg.precision.minSeverity = "HIGH";
        cfg.precision.minConfidence = "MEDIUM";
        List<Item> items = List.of(
                new Item("INFO", "LOW", "R1"),
                new Item("HIGH", "MEDIUM", "R2"),
                new Item("CRITICAL", "HIGH", "R3"));
        List<Item> filtered = FindingFilter.filter(items, Item::severity, Item::confidence, Item::ruleId, cfg);
        assertEquals(2, filtered.size());
        assertEquals("R2", filtered.get(0).ruleId());
        assertEquals("R3", filtered.get(1).ruleId());
    }

    @Test
    void includeExcludeRuleIdsApply() {
        DriftInspectorConfig cfg = new DriftInspectorConfig();
        cfg.precision.includeRuleIds = List.of("R2", "R3");
        cfg.precision.excludeRuleIds = List.of("R3");
        List<Item> items = List.of(new Item("HIGH", "HIGH", "R1"), new Item("HIGH", "HIGH", "R2"), new Item("HIGH", "HIGH", "R3"));
        List<Item> filtered = FindingFilter.filter(items, Item::severity, Item::confidence, Item::ruleId, cfg);
        assertEquals(1, filtered.size());
        assertEquals("R2", filtered.get(0).ruleId());
    }
}
