package com.backendmcp.vaadin;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import java.util.Map;

@JsonAutoDetect(fieldVisibility = JsonAutoDetect.Visibility.ANY, getterVisibility = JsonAutoDetect.Visibility.NONE, isGetterVisibility = JsonAutoDetect.Visibility.NONE)
public class UserFlowEdge {
    public static final String SCHEMA_V2 = "2.0";
    private final String schemaVersion;
    private final String from;
    private final String to;
    private final boolean dynamic;
    private final String confidence;
    private final String ruleId;
    private final List<String> evidence;
    private final Map<String, String> metadata;

    public UserFlowEdge(String from, String to, boolean dynamic) {
        this(SCHEMA_V2, from, to, dynamic, "HIGH", dynamic ? "USER_FLOW_DYNAMIC_EDGE" : "USER_FLOW_STATIC_EDGE", List.of(), Map.of());
    }

    public UserFlowEdge(String schemaVersion, String from, String to, boolean dynamic, String confidence, String ruleId, List<String> evidence, Map<String, String> metadata) {
        this.schemaVersion = (schemaVersion == null || schemaVersion.isBlank()) ? SCHEMA_V2 : schemaVersion;
        this.from = from;
        this.to = to;
        this.dynamic = dynamic;
        this.confidence = confidence == null || confidence.isBlank() ? "HIGH" : confidence;
        this.ruleId = ruleId == null || ruleId.isBlank() ? (dynamic ? "USER_FLOW_DYNAMIC_EDGE" : "USER_FLOW_STATIC_EDGE") : ruleId;
        this.evidence = evidence == null ? List.of() : List.copyOf(evidence);
        this.metadata = metadata == null ? Map.of() : Map.copyOf(metadata);
    }

    @JsonProperty("schemaVersion") public String schemaVersion() { return schemaVersion; }
    public String from() { return from; }
    public String to() { return to; }
    public boolean isDynamic() { return dynamic; }
    public String getConfidence() { return confidence; }
    public String getRuleId() { return ruleId; }
    public List<String> getEvidence() { return evidence; }
    public Map<String, String> getMetadata() { return metadata; }
}
