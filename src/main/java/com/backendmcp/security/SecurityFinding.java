package com.backendmcp.security;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;

@JsonAutoDetect(fieldVisibility = Visibility.ANY, getterVisibility = Visibility.NONE, isGetterVisibility = Visibility.NONE)
public class SecurityFinding {
    private final SecurityCategory category;
    private final SecuritySeverity severity;
    private final String ruleId;
    private final String className;
    private final String methodName;
    private final String description;
    private final String recommendation;
    private final String confidence;
    private final java.util.List<String> evidence;
    private final java.util.Map<String, String> metadata;

    public SecurityFinding(SecurityCategory category, SecuritySeverity severity, String ruleId,
                           String className, String methodName, String description, String recommendation) {
        this(category, severity, ruleId, className, methodName, description, recommendation,
                defaultConfidence(severity), java.util.List.of(), java.util.Map.of());
    }

    public SecurityFinding(SecurityCategory category, SecuritySeverity severity, String ruleId,
                           String className, String methodName, String description, String recommendation,
                           String confidence, java.util.List<String> evidence, java.util.Map<String, String> metadata) {
        this.category = category;
        this.severity = severity;
        this.ruleId = ruleId;
        this.className = className;
        this.methodName = methodName;
        this.description = description;
        this.recommendation = recommendation;
        this.confidence = confidence == null || confidence.isBlank() ? defaultConfidence(severity) : confidence;
        this.evidence = evidence == null ? java.util.List.of() : java.util.List.copyOf(evidence);
        this.metadata = metadata == null ? java.util.Map.of() : java.util.Map.copyOf(metadata);
    }

    private static String defaultConfidence(SecuritySeverity severity) {
        if (severity == null) return "MEDIUM";
        return switch (severity) {
            case CRITICAL, HIGH -> "HIGH";
            case MEDIUM -> "MEDIUM";
            case LOW, INFO -> "LOW";
        };
    }

    @JsonProperty("schemaVersion")
    public String schemaVersion() { return "2.0"; }
    public SecurityCategory getCategory() { return category; }
    public SecuritySeverity getSeverity() { return severity; }
    public String getRuleId() { return ruleId; }
    public String getClassName() { return className; }
    public String getMethodName() { return methodName; }
    public String getDescription() { return description; }
    public String getRecommendation() { return recommendation; }
    public String getConfidence() { return confidence; }
    public java.util.List<String> getEvidence() { return evidence; }
    public java.util.Map<String, String> getMetadata() { return metadata; }
}