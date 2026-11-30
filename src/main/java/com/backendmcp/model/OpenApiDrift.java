package com.backendmcp.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;
import java.util.List;

@JsonAutoDetect(fieldVisibility = Visibility.ANY, getterVisibility = Visibility.NONE, isGetterVisibility = Visibility.NONE)
public class OpenApiDrift {
    private final DriftType type;
    private final Severity severity;
    private final String location;
    private final String description;
    private final String recommendation;
    private final String controllerEndpoint;
    private final String openApiPath;
    private final String vaadinPath;
    private final java.util.Map<String, String> details;
    private final String confidence;
    private final String ruleId;
    private final List<String> evidence;
    private final java.util.Map<String, String> metadata;

    public OpenApiDrift(DriftType type, Severity severity, String location, String description,
                        String recommendation, String controllerEndpoint, String openApiPath, String vaadinPath,
                        java.util.Map<String, String> details) {
        this(type, severity, location, description, recommendation, controllerEndpoint, openApiPath, vaadinPath,
                details, "MEDIUM", type == null ? "OPENAPI_DRIFT" : type.name(), List.of(), java.util.Map.of());
    }

    public OpenApiDrift(DriftType type, Severity severity, String location, String description,
                        String recommendation, String controllerEndpoint, String openApiPath, String vaadinPath,
                        java.util.Map<String, String> details, String confidence, String ruleId, List<String> evidence) {
        this(type, severity, location, description, recommendation, controllerEndpoint, openApiPath, vaadinPath,
                details, confidence, ruleId, evidence, java.util.Map.of());
    }

    public OpenApiDrift(DriftType type, Severity severity, String location, String description,
                        String recommendation, String controllerEndpoint, String openApiPath, String vaadinPath,
                        java.util.Map<String, String> details, String confidence, String ruleId, List<String> evidence,
                        java.util.Map<String, String> metadata) {
        this.type = type;
        this.severity = severity;
        this.location = location;
        this.description = description;
        this.recommendation = recommendation;
        this.controllerEndpoint = controllerEndpoint;
        this.openApiPath = openApiPath;
        this.vaadinPath = vaadinPath;
        this.details = details == null ? java.util.Map.of() : java.util.Map.copyOf(details);
        this.confidence = confidence;
        this.ruleId = ruleId;
        this.evidence = evidence == null ? List.of() : List.copyOf(evidence);
        this.metadata = metadata == null ? java.util.Map.of() : java.util.Map.copyOf(metadata);
    }

    public enum DriftType {
        CONTROLLER_NOT_IN_OPENAPI("Controller endpoint not documented in OpenAPI spec"),
        OPENAPI_NOT_IN_CONTROLLER("OpenAPI path not implemented in controller"),
        VAADIN_NOT_IN_OPENAPI("Vaadin view not documented in OpenAPI spec"),
        OPENAPI_NOT_IN_VAADIN("OpenAPI path not covered by Vaadin view"),
        PATH_MISMATCH("Path pattern mismatch between controller and OpenAPI"),
        METHOD_MISMATCH("HTTP method mismatch between controller and OpenAPI"),
        PARAMETER_MISMATCH("Parameter mismatch between controller and OpenAPI"),
        RESPONSE_MISMATCH("Response type mismatch between controller and OpenAPI"),
        REQUEST_BODY_MISMATCH("Request body mismatch between controller and OpenAPI"),
        SECURITY_MISMATCH("Security requirements mismatch"),
        MISSING_OPERATION_ID("Missing operationId in OpenAPI"),
        MISSING_TAGS("Missing tags in OpenAPI"),
        DEPRECATED_MISMATCH("Deprecated status mismatch"),
        SCHEMA_MISMATCH("Schema definition mismatch"),
        MISSING_REQUIRED_PARAMETER("Required parameter missing in OpenAPI"),
        EXTRA_PARAMETER_IN_OPENAPI("Extra parameter in OpenAPI not in controller"),
        CONTROLLER_PATH_VARIABLE_MISMATCH("Path variable name mismatch between controller and OpenAPI"),
        VAADIN_NAVIGATION_NOT_IN_OPENAPI("Vaadin navigation target not in OpenAPI"),
        OPENAPI_PATH_NOT_REACHABLE_FROM_VAADIN("OpenAPI path not reachable from any Vaadin view");

        private final String defaultDescription;

        DriftType(String defaultDescription) {
            this.defaultDescription = defaultDescription;
        }

        public String getDefaultDescription() {
            return defaultDescription;
        }
    }

    public enum Severity {
        CRITICAL("CRITICAL"),
        HIGH("HIGH"),
        MEDIUM("MEDIUM"),
        LOW("LOW"),
        INFO("INFO");

        private final String value;

        Severity(String value) {
            this.value = value;
        }

        public String getValue() {
            return value;
        }
    }

    public DriftType type() { return type; }
    public Severity severity() { return severity; }
    public String location() { return location; }
    public String description() { return description; }
    public String recommendation() { return recommendation; }
    public String controllerEndpoint() { return controllerEndpoint; }
    public String openApiPath() { return openApiPath; }
    public String vaadinPath() { return vaadinPath; }
    public java.util.Map<String, String> details() { return details; }
    public String confidence() { return confidence; }
    @JsonProperty("schemaVersion")
    public String schemaVersion() { return "2.0"; }

    public String ruleId() { return ruleId; }
    public List<String> evidence() { return evidence; }
    public java.util.Map<String, String> metadata() { return metadata; }

    @Override
    public String toString() {
        return "OpenApiDrift{" +
                "type=" + type +
                ", severity=" + severity +
                ", location='" + location + '\'' +
                ", description='" + description + '\'' +
                ", controllerEndpoint='" + controllerEndpoint + '\'' +
                ", openApiPath='" + openApiPath + '\'' +
                ", vaadinPath='" + vaadinPath + '\'' +
                ", confidence='" + confidence + '\'' +
                ", ruleId='" + ruleId + '\'' +
                '}';
    }
}