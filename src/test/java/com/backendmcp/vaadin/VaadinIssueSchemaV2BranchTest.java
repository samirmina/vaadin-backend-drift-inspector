package com.backendmcp.vaadin;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class VaadinIssueSchemaV2BranchTest {

    @Test
    void accessibilityIssueDefaults() {
        VaadinAccessibilityIssue i = new VaadinAccessibilityIssue(null, null, null, null, "d", "e", "s", null, null, null, null);
        assertEquals("2.0", i.schemaVersion());
        assertEquals("MEDIUM", i.confidence());
        assertEquals("VAADIN_A11Y_ISSUE", i.ruleId());
        assertEquals(List.of(), i.evidence());
        assertEquals(Map.of(), i.metadata());
    }

    @Test
    void accessibilityIssueKeepsExplicitValues() {
        VaadinAccessibilityIssue i = new VaadinAccessibilityIssue("V","/","T","HIGH","d","e","s","LOW","R",List.of("ev"),Map.of("k","v"));
        assertEquals("LOW", i.confidence());
        assertEquals("R", i.ruleId());
        assertEquals(List.of("ev"), i.evidence());
        assertEquals(Map.of("k","v"), i.metadata());
    }

    @Test
    void accessibilityIssueBlankDefaults() {
        VaadinAccessibilityIssue i = new VaadinAccessibilityIssue("V","/","T","WARN","d","e","s"," ","",null,null);
        assertEquals("LOW", i.confidence());
        assertEquals("VAADIN_A11Y_T", i.ruleId());
        assertEquals(List.of(), i.evidence());
        assertEquals(Map.of(), i.metadata());
    }

    @Test
    void accessibilitySeverityMapping() {
        assertEquals("HIGH", new VaadinAccessibilityIssue("V","/","T","CRITICAL","d","e","s").confidence());
        assertEquals("HIGH", new VaadinAccessibilityIssue("V","/","T","HIGH","d","e","s").confidence());
        assertEquals("MEDIUM", new VaadinAccessibilityIssue("V","/","T","MEDIUM","d","e","s").confidence());
        assertEquals("LOW", new VaadinAccessibilityIssue("V","/","T","LOW","d","e","s").confidence());
        assertEquals("LOW", new VaadinAccessibilityIssue("V","/","T","INFO","d","e","s").confidence());
    }

    @Test
    void layoutIssueDefaultsAndMapping() {
        VaadinLayoutIssue i = new VaadinLayoutIssue(null,null,null,null,"d","e","s",null,null,null,null);
        assertEquals("2.0", i.schemaVersion());
        assertEquals("MEDIUM", i.confidence());
        assertEquals("VAADIN_LAYOUT_ISSUE", i.ruleId());
        assertEquals("HIGH", new VaadinLayoutIssue("V","/","T","CRITICAL","d","e","s").confidence());
        assertEquals("LOW", new VaadinLayoutIssue("V","/","T","LOW","d","e","s").confidence());
    }

    @Test
    void styleIssueDefaultsAndMapping() {
        VaadinStyleIssue i = new VaadinStyleIssue(null,null,null,null,"d","e","s",null,null,null,null);
        assertEquals("2.0", i.schemaVersion());
        assertEquals("MEDIUM", i.confidence());
        assertEquals("VAADIN_STYLE_ISSUE", i.ruleId());
        assertEquals("HIGH", new VaadinStyleIssue("V","/","T","HIGH","d","e","s").confidence());
        assertEquals("LOW", new VaadinStyleIssue("V","/","T","INFO","d","e","s").confidence());
    }

    @Test
    void layoutStyleBlankDefaults() {
        VaadinLayoutIssue l = new VaadinLayoutIssue("V","/","T","WARN","d","e","s"," ","",null,null);
        assertEquals("LOW", l.confidence());
        assertEquals("VAADIN_LAYOUT_T", l.ruleId());
        VaadinStyleIssue s = new VaadinStyleIssue("V","/","T","WARN","d","e","s"," ","",null,null);
        assertEquals("LOW", s.confidence());
        assertEquals("VAADIN_STYLE_T", s.ruleId());
    }
}
