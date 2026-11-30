package com.backendmcp.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;
import java.util.List;
import java.util.Map;

@JsonAutoDetect(fieldVisibility = Visibility.ANY, getterVisibility = Visibility.NONE, isGetterVisibility = Visibility.NONE)
public class StructuralIssue {
    private final StructuralIssueType type;
    private final String location;
    private final String description;
    private final String severity;
    private final String confidence;
    private final String ruleId;
    private final List<String> evidence;
    private final Map<String, String> metadata;

    public StructuralIssue(StructuralIssueType type, String location, String description) {
        this(type, location, description, "MEDIUM", "MEDIUM",
                type == null ? "STRUCTURAL_ISSUE" : type.name(), List.of(), Map.of());
    }

    public StructuralIssue(StructuralIssueType type, String location, String description,
                           String severity, String confidence, String ruleId,
                           List<String> evidence, Map<String, String> metadata) {
        this.type = type;
        this.location = location;
        this.description = description;
        this.severity = severity;
        this.confidence = confidence;
        this.ruleId = ruleId;
        this.evidence = evidence == null ? List.of() : List.copyOf(evidence);
        this.metadata = metadata == null ? Map.of() : Map.copyOf(metadata);
    }

    @JsonProperty("schemaVersion")
    public String schemaVersion() { return "2.0"; }
    public StructuralIssueType getType() { return type; }
    public String getLocation() { return location; }
    public String getDescription() { return description; }
    public String getSeverity() { return severity; }
    public String getConfidence() { return confidence; }
    public String getRuleId() { return ruleId; }
    public List<String> getEvidence() { return evidence; }
    public Map<String, String> getMetadata() { return metadata; }
}