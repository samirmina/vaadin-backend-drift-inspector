package com.backendmcp.vaadin;


import com.fasterxml.jackson.annotation.JsonProperty;import java.util.List;

/**
 * Result of layout fix generation for Vaadin views.
 */
public record VaadinLayoutFixResult(
    List<VaadinLayoutFix> fixes,
    int totalViewsProcessed,
    int totalFixesApplied,
    int criticalFixes,
    int highFixes,
    int mediumFixes,
    int lowFixes
) {
        @JsonProperty("schemaVersion")
        public String schemaVersion() { return "2.0"; }

    public String toSummary() {
        StringBuilder sb = new StringBuilder();
        sb.append("=== Vaadin Layout Fix Generation Report ===\n");
            sb.append("Schema Version: ").append(schemaVersion()).append("\n");
        sb.append("Views processed: ").append(totalViewsProcessed).append("\n");
        sb.append("Total fixes applied: ").append(totalFixesApplied).append("\n");
        sb.append("  Critical: ").append(criticalFixes).append("\n");
        sb.append("  High: ").append(highFixes).append("\n");
        sb.append("  Medium: ").append(mediumFixes).append("\n");
        sb.append("  Low: ").append(lowFixes).append("\n\n");

        if (totalFixesApplied == 0) {
            sb.append("No fixes needed. All views follow best practices.\n");
            return sb.toString();
        }

        sb.append("Fixes applied:\n");
        for (VaadinLayoutFix fix : fixes) {
            sb.append("  [").append(fix.issueType()).append("] ")
                .append(fix.viewClass()).append(" (").append(fix.routePath()).append(")\n");
            sb.append("    Original: ").append(fix.originalCode()).append("\n");
            sb.append("    Fixed: ").append(fix.fixedCode()).append("\n");
            sb.append("    Description: ").append(fix.description()).append("\n\n");
        }

        return sb.toString();
    }
}
