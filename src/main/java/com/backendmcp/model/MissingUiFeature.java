package com.backendmcp.model;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;
import java.util.List;
import java.util.Map;

@JsonAutoDetect(fieldVisibility = Visibility.ANY, getterVisibility = Visibility.NONE, isGetterVisibility = Visibility.NONE)
public class MissingUiFeature {
    private final String controllerClass;
    private final String methodName;
    private final String endpoint;
    private final String returnType;
    private final String severity;
    private final String confidence;
    private final String ruleId;
    private final List<String> evidence;
    private final Map<String, String> metadata;

    public MissingUiFeature(String controllerClass, String methodName, String endpoint, String returnType) {
        this(controllerClass, methodName, endpoint, returnType, "MEDIUM", "MEDIUM", "MISSING_UI_FEATURE",
                List.of(), Map.of());
    }

    public MissingUiFeature(String controllerClass, String methodName, String endpoint, String returnType,
                            String severity, String confidence, String ruleId,
                            List<String> evidence, Map<String, String> metadata) {
        this.controllerClass = controllerClass;
        this.methodName = methodName;
        this.endpoint = endpoint;
        this.returnType = returnType;
        this.severity = severity;
        this.confidence = confidence;
        this.ruleId = ruleId;
        this.evidence = evidence == null ? List.of() : List.copyOf(evidence);
        this.metadata = metadata == null ? Map.of() : Map.copyOf(metadata);
    }

    public String getControllerClass() { return controllerClass; }
    public String getMethodName() { return methodName; }
    public String getEndpoint() { return endpoint; }
    public String getReturnType() { return returnType; }
    public String getSeverity() { return severity; }
    public String getConfidence() { return confidence; }
    public String getRuleId() { return ruleId; }
    public List<String> getEvidence() { return evidence; }
    public Map<String, String> getMetadata() { return metadata; }

    @com.fasterxml.jackson.annotation.JsonProperty("schemaVersion")
    public String schemaVersion() { return "2.0"; }
}