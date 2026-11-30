package com.backendmcp.vaadin;


import com.fasterxml.jackson.annotation.JsonProperty;import java.util.List;

/**
 * Result of styling analysis for Vaadin views.
 */
public record VaadinStyleReport(
    List<VaadinStyleIssue> issues,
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
        sb.append("=== Vaadin Styling Analysis Report ===\n");
        sb.append("Schema Version: ").append(schemaVersion()).append("\n");
        sb.append("Views analyzed: ").append(totalViewsAnalyzed).append("\n");
        sb.append("Total style issues: ").append(totalIssues).append("\n");
        sb.append("  Critical: ").append(criticalIssues).append("\n");
        sb.append("  High: ").append(highIssues).append("\n");
        sb.append("  Medium: ").append(mediumIssues).append("\n");
        sb.append("  Low: ").append(lowIssues).append("\n\n");

        if (totalIssues == 0) {
            sb.append("No styling issues found. All views follow styling best practices.\n");
            return sb.toString();
        }

        sb.append("Issues:\n");
        for (VaadinStyleIssue issue : issues) {
            sb.append("  [").append(issue.severity()).append("] ")
                .append(issue.viewClass()).append(" (").append(issue.routePath()).append(")\n");
            sb.append("    ").append(issue.issueType()).append(": ").append(issue.description()).append("\n");
            sb.append("    Element: ").append(issue.element()).append("\n");
            sb.append("    Suggestion: ").append(issue.suggestion()).append("\n\n");
        }

        return sb.toString();
    }
}
