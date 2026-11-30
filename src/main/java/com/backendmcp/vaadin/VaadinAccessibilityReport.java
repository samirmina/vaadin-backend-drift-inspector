package com.backendmcp.vaadin;


import com.fasterxml.jackson.annotation.JsonProperty;import java.util.List;

/**
 * Result of accessibility analysis for Vaadin views.
 */
public record VaadinAccessibilityReport(
    List<VaadinAccessibilityIssue> issues,
    int totalViewsAnalyzed,
    int totalIssues,
    int criticalIssues,
    int highIssues,
    int mediumIssues,
    int lowIssues
) {
    @JsonProperty("schemaVersion")
        public String schemaVersion() { return "2.0"; }

    public boolean hasIssues() {
        return totalIssues > 0;
    }

    public String toSummary() {
        StringBuilder sb = new StringBuilder();
        sb.append("=== Vaadin Accessibility Analysis Report ===\n");
        sb.append("Schema Version: ").append(schemaVersion()).append("\n");
        sb.append("Views analyzed: ").append(totalViewsAnalyzed).append("\n");
        sb.append("Total accessibility issues: ").append(totalIssues).append("\n");
        sb.append("  Critical: ").append(criticalIssues).append("\n");
        sb.append("  High: ").append(highIssues).append("\n");
        sb.append("  Medium: ").append(mediumIssues).append("\n");
        sb.append("  Low: ").append(lowIssues).append("\n\n");

        if (totalIssues == 0) {
            sb.append("No accessibility issues found. All views are accessible.\n");
            return sb.toString();
        }

        sb.append("Issues:\n");
        for (VaadinAccessibilityIssue issue : issues) {
            sb.append("  [").append(issue.severity()).append("] ")
                .append(issue.viewClass()).append(" (").append(issue.routePath()).append(")\n");
            sb.append("    ").append(issue.issueType()).append(": ").append(issue.description()).append("\n");
            sb.append("    Element: ").append(issue.element()).append("\n");
            sb.append("    Suggestion: ").append(issue.suggestion()).append("\n\n");
        }

        return sb.toString();
    }
}
