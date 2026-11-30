package com.backendmcp.model;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;
import java.util.List;
import java.util.Map;

@JsonAutoDetect(fieldVisibility = Visibility.ANY, getterVisibility = Visibility.NONE, isGetterVisibility = Visibility.NONE)
public class OrphanedBinding {
    private final String vaadinElement;
    private final String bindingType;
    private final String missingBackendField;
    private final String severity;
    private final String confidence;
    private final String ruleId;
    private final List<String> evidence;
    private final Map<String, String> metadata;

    public OrphanedBinding(String vaadinElement, String bindingType, String missingBackendField, String severity) {
        this(vaadinElement, bindingType, missingBackendField, severity, "MEDIUM", "ORPHANED_BINDING",
                List.of(), Map.of());
    }

    public OrphanedBinding(String vaadinElement, String bindingType, String missingBackendField, String severity,
                           String confidence, String ruleId, List<String> evidence, Map<String, String> metadata) {
        this.vaadinElement = vaadinElement;
        this.bindingType = bindingType;
        this.missingBackendField = missingBackendField;
        this.severity = severity;
        this.confidence = confidence;
        this.ruleId = ruleId;
        this.evidence = evidence == null ? List.of() : List.copyOf(evidence);
        this.metadata = metadata == null ? Map.of() : Map.copyOf(metadata);
    }

    public String getVaadinElement() { return vaadinElement; }
    public String getBindingType() { return bindingType; }
    public String getMissingBackendField() { return missingBackendField; }
    public String getSeverity() { return severity; }
    public String getConfidence() { return confidence; }
    public String getRuleId() { return ruleId; }
    public List<String> getEvidence() { return evidence; }
    public Map<String, String> getMetadata() { return metadata; }

    @com.fasterxml.jackson.annotation.JsonProperty("schemaVersion")
    public String schemaVersion() { return "2.0"; }
}