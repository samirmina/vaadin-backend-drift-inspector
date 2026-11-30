package com.backendmcp.dataflow;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;

@JsonAutoDetect(fieldVisibility = Visibility.ANY, getterVisibility = Visibility.NONE, isGetterVisibility = Visibility.NONE)
public class DataFlowIssue {
    private DataFlowIssueType type;
    private DataFlowSeverity severity;
    private String location;
    private String description;
    private String recommendation;
    private String confidence;
    private String ruleId;
    private java.util.List<String> evidence;
    private java.util.Map<String, String> metadata;

    public DataFlowIssue(DataFlowIssueType type, DataFlowSeverity severity, String location, 
                         String description, String recommendation) {
        this(type, severity, location, description, recommendation,
                defaultConfidence(severity), type == null ? "DATAFLOW_ISSUE" : type.name(),
                java.util.List.of(), java.util.Map.of());
    }

    public DataFlowIssue(DataFlowIssueType type, DataFlowSeverity severity, String location,
                         String description, String recommendation, String confidence, String ruleId,
                         java.util.List<String> evidence, java.util.Map<String, String> metadata) {
        this.type = type;
        this.severity = severity;
        this.location = location;
        this.description = description;
        this.recommendation = recommendation;
        this.confidence = confidence == null || confidence.isBlank() ? defaultConfidence(severity) : confidence;
        this.ruleId = ruleId == null || ruleId.isBlank() ? (type == null ? "DATAFLOW_ISSUE" : type.name()) : ruleId;
        this.evidence = evidence == null ? java.util.List.of() : java.util.List.copyOf(evidence);
        this.metadata = metadata == null ? java.util.Map.of() : java.util.Map.copyOf(metadata);
    }

    private static String defaultConfidence(DataFlowSeverity severity) {
        if (severity == null) return "MEDIUM";
        return switch (severity) {
            case CRITICAL, HIGH -> "HIGH";
            case MEDIUM -> "MEDIUM";
            case LOW, INFO -> "LOW";
        };
    }

    @JsonProperty("schemaVersion")
    public String schemaVersion() { return "2.0"; }
    public DataFlowIssueType getType() { return type; }
    public DataFlowSeverity getSeverity() { return severity; }
    public String getLocation() { return location; }
    public String getDescription() { return description; }
    public String getRecommendation() { return recommendation; }
    public String getConfidence() { return confidence; }
    public String getRuleId() { return ruleId; }
    public java.util.List<String> getEvidence() { return evidence; }
    public java.util.Map<String, String> getMetadata() { return metadata; }
}