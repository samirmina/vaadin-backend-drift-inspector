package com.backendmcp.performance;


import com.fasterxml.jackson.annotation.JsonProperty;import java.util.List;

/**
 * Result of performance profiling for a backend project.
 */
public record PerformanceProfile(
    List<PerformanceIssue> issues,
    int totalClasses,
    int totalMethods,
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
        sb.append("=== Performance Profile Report ===\n");
            sb.append("Schema Version: ").append(schemaVersion()).append("\n");
        sb.append("Total Classes: ").append(totalClasses).append("\n");
        sb.append("Total Methods: ").append(totalMethods).append("\n");
        sb.append("Total Issues: ").append(totalIssues).append("\n");
        sb.append("  Critical: ").append(criticalIssues).append("\n");
        sb.append("  High: ").append(highIssues).append("\n");
        sb.append("  Medium: ").append(mediumIssues).append("\n");
        sb.append("  Low: ").append(lowIssues).append("\n\n");

        if (totalIssues == 0) {
            sb.append("No performance issues found.\n");
            return sb.toString();
        }

        sb.append("Issues:\n");
        for (PerformanceIssue issue : issues) {
            sb.append("  [").append(issue.severity()).append("] ")
                .append(issue.className()).append("#").append(issue.methodName())
                .append(" (line ").append(issue.lineNumber()).append(")\n")
                .append("    ").append(issue.issueType()).append(": ")
                .append(issue.description()).append("\n")
                .append("    Suggestion: ").append(issue.suggestion()).append("\n\n");
        }

        return sb.toString();
    }
}
