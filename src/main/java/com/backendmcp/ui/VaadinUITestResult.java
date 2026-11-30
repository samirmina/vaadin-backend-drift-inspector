package com.backendmcp.ui;


import com.fasterxml.jackson.annotation.JsonProperty;import java.util.List;

public record VaadinUITestResult(
    int passed,
    int failed,
    List<UITestResult> results,
    String baseUrl,
    String error
) {
        @JsonProperty("schemaVersion")
        public String schemaVersion() { return "2.0"; }

    public VaadinUITestResult(int passed, int failed, List<UITestResult> results, String baseUrl) {
        this(passed, failed, results, baseUrl, null);
    }

    public int total() {
        return passed + failed;
    }

    public double successRate() {
        int total = total();
        return total > 0 ? (double) passed / total * 100 : 0;
    }

    public String toSummary() {
        StringBuilder sb = new StringBuilder();
        sb.append("=== Vaadin UI Smoke Test Results ===\n");
            sb.append("Schema Version: ").append(schemaVersion()).append("\n");
        sb.append("Base URL: ").append(baseUrl).append("\n");
        sb.append("Total: ").append(total()).append(" | Passed: ").append(passed).append(" | Failed: ").append(failed).append("\n");
        sb.append("Success Rate: ").append(String.format("%.1f%%", successRate())).append("\n\n");
        
        for (UITestResult result : results) {
            sb.append(result.success() ? "✓ " : "✗ ")
              .append(result.name()).append(" (").append(result.durationMs()).append("ms)");
            if (!result.success() && result.errorMessage() != null) {
                sb.append(" - ").append(result.errorMessage());
            }
            sb.append("\n");
        }
        
        if (error != null) {
            sb.append("\nError: ").append(error);
        }
        
        return sb.toString();
    }
}