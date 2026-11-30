package com.backendmcp.performance;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import java.util.Map;

/**
 * Represents a single performance issue detected in a backend project.
 */
@JsonAutoDetect(fieldVisibility = Visibility.ANY, getterVisibility = Visibility.NONE, isGetterVisibility = Visibility.NONE)
public record PerformanceIssue(
    String issueType,
    String severity,
    String className,
    String methodName,
    String description,
    String suggestion,
    int lineNumber,
    String confidence,
    String ruleId,
    List<String> evidence,
    Map<String, String> metadata
) {
    public PerformanceIssue(String issueType, String severity, String className, String methodName,
                            String description, String suggestion, int lineNumber) {
        this(issueType, severity, className, methodName, description, suggestion, lineNumber,
                defaultConfidence(severity),
                defaultRuleId(issueType),
                defaultEvidence(className, methodName, lineNumber),
                defaultMetadata(className, methodName, lineNumber));
    }

    @JsonProperty("schemaVersion")
    public String schemaVersion() { return "2.0"; }

    private static String defaultConfidence(String severity) {
        if ("CRITICAL".equalsIgnoreCase(severity) || "HIGH".equalsIgnoreCase(severity)) return "HIGH";
        if ("LOW".equalsIgnoreCase(severity)) return "LOW";
        return "MEDIUM";
    }

    private static String defaultRuleId(String issueType) {
        if (issueType == null || issueType.isBlank()) return "PERFORMANCE_ISSUE";
        return "PERF_" + issueType.trim().toUpperCase().replaceAll("[^A-Z0-9]+", "_");
    }

    private static List<String> defaultEvidence(String className, String methodName, int lineNumber) {
        return List.of("class=" + className, "method=" + methodName, "line=" + lineNumber);
    }

    private static Map<String, String> defaultMetadata(String className, String methodName, int lineNumber) {
        return Map.of("className", className == null ? "" : className,
                "methodName", methodName == null ? "" : methodName,
                "lineNumber", String.valueOf(lineNumber));
    }
}
