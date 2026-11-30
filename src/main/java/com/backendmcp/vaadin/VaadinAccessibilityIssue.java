package com.backendmcp.vaadin;

import java.util.List;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Map;

/**
 * A single issue detected in a Vaadin view.
 */
public record VaadinAccessibilityIssue(
    String viewClass,
    String routePath,
    String issueType,
    String severity,
    String description,
    String element,
    String suggestion,
    String confidence,
    String ruleId,
    List<String> evidence,
    Map<String, String> metadata
) {
    public VaadinAccessibilityIssue(String viewClass, String routePath, String issueType, String severity,
                             String description, String element, String suggestion) {
        this(viewClass, routePath, issueType, severity, description, element, suggestion,
             defaultConfidence(severity), defaultRuleId(issueType), List.of(),
             Map.of("viewClass", viewClass == null ? "" : viewClass, "routePath", routePath == null ? "" : routePath));
    }
    @JsonProperty("schemaVersion")
    public String schemaVersion() { return "2.0"; }

    public VaadinAccessibilityIssue {
        confidence = confidence == null || confidence.isBlank() ? defaultConfidence(severity) : confidence;
        ruleId = ruleId == null || ruleId.isBlank() ? defaultRuleId(issueType) : ruleId;
        evidence = evidence == null ? List.of() : List.copyOf(evidence);
        metadata = metadata == null ? Map.of() : Map.copyOf(metadata);
    }
    private static String defaultConfidence(String severity) {
        if (severity == null) return "MEDIUM";
        return switch (severity.toUpperCase()) {
            case "CRITICAL", "HIGH" -> "HIGH";
            case "MEDIUM" -> "MEDIUM";
            default -> "LOW";
        };
    }
    private static String defaultRuleId(String issueType) {
        if (issueType == null || issueType.isBlank()) return "VAADIN_A11Y_ISSUE";
        return "VAADIN_A11Y_" + issueType.toUpperCase().replaceAll("[^A-Z0-9]+", "_");
    }
}
