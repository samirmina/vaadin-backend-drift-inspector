package com.backendmcp.vaadin;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import java.util.Map;

@JsonAutoDetect(fieldVisibility = JsonAutoDetect.Visibility.ANY, getterVisibility = JsonAutoDetect.Visibility.NONE, isGetterVisibility = JsonAutoDetect.Visibility.NONE)
public class UserFlowNode {
    public static final String SCHEMA_V2 = "2.0";
    private final String schemaVersion;
    private final String id;
    private final String label;
    private final String confidence;
    private final String ruleId;
    private final List<String> evidence;
    private final Map<String, String> metadata;

    public UserFlowNode(String id, String label) {
        this(SCHEMA_V2, id, label, "HIGH", "USER_FLOW_NODE", List.of(), Map.of());
    }

    public UserFlowNode(String schemaVersion, String id, String label, String confidence, String ruleId, List<String> evidence, Map<String, String> metadata) {
        this.schemaVersion = (schemaVersion == null || schemaVersion.isBlank()) ? SCHEMA_V2 : schemaVersion;
        this.id = id;
        this.label = label;
        this.confidence = confidence == null || confidence.isBlank() ? "HIGH" : confidence;
        this.ruleId = ruleId == null || ruleId.isBlank() ? "USER_FLOW_NODE" : ruleId;
        this.evidence = evidence == null ? List.of() : List.copyOf(evidence);
        this.metadata = metadata == null ? Map.of() : Map.copyOf(metadata);
    }

    @JsonProperty("schemaVersion") public String schemaVersion() { return schemaVersion; }
    public String getId() { return id; }
    public String getLabel() { return label; }
    public String getConfidence() { return confidence; }
    public String getRuleId() { return ruleId; }
    public List<String> getEvidence() { return evidence; }
    public Map<String, String> getMetadata() { return metadata; }
}
