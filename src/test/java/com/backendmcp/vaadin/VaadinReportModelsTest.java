package com.backendmcp.vaadin;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class VaadinReportModelsTest {

    @Test
    void styleIssueRecordHoldsValues() {
        VaadinStyleIssue issue = new VaadinStyleIssue(
                "com.example.MainView", "/main", "HardcodedColor", "HIGH",
                "Uses hardcoded color", "Button", "Use theme variable");
        assertEquals("com.example.MainView", issue.viewClass());
        assertEquals("/main", issue.routePath());
        assertEquals("HardcodedColor", issue.issueType());
        assertEquals("HIGH", issue.severity());
        assertEquals("Uses hardcoded color", issue.description());
        assertEquals("Button", issue.element());
        assertEquals("Use theme variable", issue.suggestion());
    }

    @Test
    void layoutIssueRecordHoldsValues() {
        VaadinLayoutIssue issue = new VaadinLayoutIssue(
                "V", "/", "MissingAlignment", "LOW", "d", "e", "s");
        assertEquals("V", issue.viewClass());
        assertEquals("MissingAlignment", issue.issueType());
        assertEquals("LOW", issue.severity());
    }

    @Test
    void accessibilityIssueRecordHoldsValues() {
        VaadinAccessibilityIssue issue = new VaadinAccessibilityIssue(
                "V", "/", "MissingAriaLabel", "CRITICAL", "d", "e", "s");
        assertEquals("MissingAriaLabel", issue.issueType());
        assertEquals("CRITICAL", issue.severity());
    }

    @Test
    void layoutFixRecordHoldsValues() {
        VaadinLayoutFix fix = new VaadinLayoutFix(
                "V", "/", "FixedWidth", "setWidth(\"100px\")", "setWidthFull()", "Use responsive width");
        assertEquals("FixedWidth", fix.issueType());
        assertEquals("setWidth(\"100px\")", fix.originalCode());
        assertEquals("setWidthFull()", fix.fixedCode());
        assertEquals("Use responsive width", fix.description());
    }

    @Test
    void styleReportNoIssuesSummaryAndFlags() {
        VaadinStyleReport report = new VaadinStyleReport(List.of(), 3, 0, 0, 0, 0, 0);
        assertFalse(report.hasIssues());
        assertEquals(3, report.totalViewsAnalyzed());
        String summary = report.toSummary();
        assertTrue(summary.contains("Vaadin Styling Analysis Report"));
        assertTrue(summary.contains("Views analyzed: 3"));
        assertTrue(summary.contains("No styling issues found"));
        assertFalse(summary.contains("Issues:"));
    }

    @Test
    void styleReportWithIssuesSummaryListsDetails() {
        VaadinStyleIssue issue = new VaadinStyleIssue(
                "com.example.MainView", "/main", "HardcodedColor", "HIGH",
                "Uses hardcoded color", "Button", "Use theme variable");
        VaadinStyleReport report = new VaadinStyleReport(List.of(issue), 1, 1, 0, 1, 0, 0);
        assertTrue(report.hasIssues());
        assertEquals(1, report.highIssues());
        String summary = report.toSummary();
        assertTrue(summary.contains("Total style issues: 1"));
        assertTrue(summary.contains("Issues:"));
        assertTrue(summary.contains("[HIGH] com.example.MainView (/main)"));
        assertTrue(summary.contains("HardcodedColor: Uses hardcoded color"));
        assertTrue(summary.contains("Element: Button"));
        assertTrue(summary.contains("Suggestion: Use theme variable"));
    }

    @Test
    void layoutReportNoIssuesSummaryAndFlags() {
        VaadinLayoutReport report = new VaadinLayoutReport(List.of(), 2, 0, 0, 0, 0, 0);
        assertFalse(report.hasIssues());
        String summary = report.toSummary();
        assertTrue(summary.contains("Vaadin Layout Analysis Report"));
        assertTrue(summary.contains("No layout issues found"));
    }

    @Test
    void layoutReportWithIssuesSummaryListsDetails() {
        VaadinLayoutIssue issue = new VaadinLayoutIssue(
                "V", "/r", "FixedSize", "MEDIUM", "bad size", "Div", "use flex");
        VaadinLayoutReport report = new VaadinLayoutReport(List.of(issue), 1, 1, 0, 0, 1, 0);
        assertTrue(report.hasIssues());
        assertEquals(1, report.mediumIssues());
        String summary = report.toSummary();
        assertTrue(summary.contains("Total issues: 1"));
        assertTrue(summary.contains("[MEDIUM] V (/r)"));
        assertTrue(summary.contains("FixedSize: bad size"));
        assertTrue(summary.contains("Element: Div"));
        assertTrue(summary.contains("Suggestion: use flex"));
    }

    @Test
    void accessibilityReportNoIssuesSummaryAndFlags() {
        VaadinAccessibilityReport report = new VaadinAccessibilityReport(List.of(), 4, 0, 0, 0, 0, 0);
        assertFalse(report.hasIssues());
        String summary = report.toSummary();
        assertTrue(summary.contains("Vaadin Accessibility Analysis Report"));
        assertTrue(summary.contains("No accessibility issues found"));
    }

    @Test
    void accessibilityReportWithIssuesSummaryListsDetails() {
        VaadinAccessibilityIssue issue = new VaadinAccessibilityIssue(
                "V", "/r", "MissingAria", "CRITICAL", "no aria", "Icon", "add label");
        VaadinAccessibilityReport report = new VaadinAccessibilityReport(List.of(issue), 1, 1, 1, 0, 0, 0);
        assertTrue(report.hasIssues());
        assertEquals(1, report.criticalIssues());
        String summary = report.toSummary();
        assertTrue(summary.contains("Total accessibility issues: 1"));
        assertTrue(summary.contains("[CRITICAL] V (/r)"));
        assertTrue(summary.contains("MissingAria: no aria"));
        assertTrue(summary.contains("Suggestion: add label"));
    }

    @Test
    void layoutFixResultNoFixesSummary() {
        VaadinLayoutFixResult result = new VaadinLayoutFixResult(List.of(), 2, 0, 0, 0, 0, 0);
        String summary = result.toSummary();
        assertTrue(summary.contains("Vaadin Layout Fix Generation Report"));
        assertTrue(summary.contains("Views processed: 2"));
        assertTrue(summary.contains("No fixes needed"));
        assertFalse(summary.contains("Fixes applied:"));
    }

    @Test
    void layoutFixResultWithFixesSummaryListsDetails() {
        VaadinLayoutFix fix = new VaadinLayoutFix(
                "V", "/r", "FixedWidth", "w1", "w2", "responsive");
        VaadinLayoutFixResult result = new VaadinLayoutFixResult(List.of(fix), 1, 1, 0, 1, 0, 0);
        assertEquals(1, result.highFixes());
        String summary = result.toSummary();
        assertTrue(summary.contains("Total fixes applied: 1"));
        assertTrue(summary.contains("Fixes applied:"));
        assertTrue(summary.contains("[FixedWidth] V (/r)"));
        assertTrue(summary.contains("Original: w1"));
        assertTrue(summary.contains("Fixed: w2"));
        assertTrue(summary.contains("Description: responsive"));
    }
}
