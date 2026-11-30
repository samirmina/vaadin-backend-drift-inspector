package com.backendmcp.verification;


import com.fasterxml.jackson.annotation.JsonProperty;import java.util.List;
import java.util.Locale;

public record DeadCodeReport(
    List<DeadClass> deadClasses,
    List<DeadMethod> deadMethods,
    List<DeadLine> deadLines,
    int totalClasses,
    int coveredClasses,
    int totalMethods,
    int coveredMethods,
    int totalLines,
    int coveredLines,
    double classCoveragePercent,
    double methodCoveragePercent,
    double lineCoveragePercent,
    String error
) {
    public DeadCodeReport(List<DeadClass> deadClasses, List<DeadMethod> deadMethods, List<DeadLine> deadLines,
                          int totalClasses, int coveredClasses, int totalMethods, int coveredMethods,
                          int totalLines, int coveredLines,
                          double classCoveragePercent, double methodCoveragePercent, double lineCoveragePercent,
                          String error) {
        this.deadClasses = deadClasses != null ? deadClasses : List.of();
        this.deadMethods = deadMethods != null ? deadMethods : List.of();
        this.deadLines = deadLines != null ? deadLines : List.of();
        this.totalClasses = totalClasses;
        this.coveredClasses = coveredClasses;
        this.totalMethods = totalMethods;
        this.coveredMethods = coveredMethods;
        this.totalLines = totalLines;
        this.coveredLines = coveredLines;
        this.classCoveragePercent = classCoveragePercent;
        this.methodCoveragePercent = methodCoveragePercent;
        this.lineCoveragePercent = lineCoveragePercent;
        this.error = error;
    }

    @JsonProperty("schemaVersion")
        public String schemaVersion() { return "2.0"; }

    public boolean hasError() { return error != null; }

    /**
     * Returns true when the project meets the hard 99.9% coverage gate
     * (no coverage gate error is present).
     */
    public boolean isSufficientlyCovered() { return error == null; }

    public int deadClassCount() { return deadClasses.size(); }
    public int deadMethodCount() { return deadMethods.size(); }
    public int deadLineCount() { return deadLines.size(); }

    public String thresholdComparison() {
        if (error != null) {
            return "FAILED - " + error.replace("\n", "; ");
        }
        return String.format(Locale.ROOT,
            "PASSED - Class: %.1f%%, Method: %.1f%%, Line: %.1f%% (all >= 99.9%%)",
            classCoveragePercent, methodCoveragePercent, lineCoveragePercent);
    }

    public String toSummary() {
        StringBuilder sb = new StringBuilder();
        if (hasError()) {
            sb.append("Error: ").append(error).append("\n");
            return sb.toString();
        }
        
        sb.append("=== Dead Code Detection Report ===\n");
        sb.append("Schema Version: ").append(schemaVersion()).append("\n");
        sb.append("Project: ").append(totalClasses).append(" classes, ").append(totalMethods).append(" methods, ").append(totalLines).append(" lines\n\n");
        
        sb.append("Coverage Summary:\n");
        sb.append(String.format("  Class: %.1f%% (%d/%d)\n", classCoveragePercent, coveredClasses, totalClasses));
        sb.append(String.format("  Method: %.1f%% (%d/%d)\n", methodCoveragePercent, coveredMethods, totalMethods));
        sb.append(String.format("  Line: %.1f%% (%d/%d)\n", lineCoveragePercent, coveredLines, totalLines));
        sb.append("\n");

        sb.append("Coverage Gate (99.9% minimum): ");
        if (error != null) {
            sb.append("FAILED - ").append(error.replace("\n", "; ")).append("\n");
        } else {
            sb.append("PASSED\n");
        }
        sb.append("\n");
        
        sb.append("Dead Code Found:\n");
        sb.append("  Dead Classes: ").append(deadClassCount()).append("\n");
        sb.append("  Dead Methods: ").append(deadMethodCount()).append("\n");
        sb.append("  Dead Lines: ").append(deadLineCount()).append("\n\n");
        
        if (!deadClasses.isEmpty()) {
            sb.append("Top Dead Classes:\n");
            for (DeadClass dc : deadClasses.stream().limit(10).toList()) {
                sb.append("  ").append(dc.toSummary()).append("\n");
            }
            sb.append("\n");
        }
        
        if (!deadMethods.isEmpty()) {
            sb.append("Top Dead Methods:\n");
            for (DeadMethod dm : deadMethods.stream().limit(10).toList()) {
                sb.append("  ").append(dm.toSummary()).append("\n");
            }
            sb.append("\n");
        }
        
        if (!deadLines.isEmpty()) {
            sb.append("Top Dead Lines (first 10):\n");
            for (DeadLine dl : deadLines.stream().limit(10).toList()) {
                sb.append("  ").append(dl.toSummary()).append("\n");
            }
        }
        
        return sb.toString();
    }
}