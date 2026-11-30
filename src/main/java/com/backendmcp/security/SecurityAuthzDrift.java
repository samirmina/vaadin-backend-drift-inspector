package com.backendmcp.security;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;
import java.util.List;
import java.util.Map;

@JsonAutoDetect(fieldVisibility = Visibility.ANY, getterVisibility = Visibility.NONE, isGetterVisibility = Visibility.NONE)
public record SecurityAuthzDrift(
    String type,
    String severity,
    String location,
    String description,
    String recommendation,
    String springSecurityExpression,
    String vaadinSecurityAnnotation,
    Map<String, String> details,
    String confidence,
    String ruleId,
    List<String> evidence,
    Map<String, String> metadata
) {
    public SecurityAuthzDrift {
        if (confidence == null || confidence.isBlank()) confidence = "MEDIUM";
        if (ruleId == null || ruleId.isBlank()) ruleId = type == null ? "SECURITY_AUTHZ_DRIFT" : type;
        if (evidence == null) evidence = List.of(); else evidence = List.copyOf(evidence);
        if (details == null) details = Map.of(); else details = Map.copyOf(details);
        if (metadata == null) metadata = Map.of(); else metadata = Map.copyOf(metadata);
    }

    public SecurityAuthzDrift(String type, String severity, String location, String description,
                              String recommendation, String springSecurityExpression,
                              String vaadinSecurityAnnotation, Map<String, String> details) {
        this(type, severity, location, description, recommendation, springSecurityExpression,
                vaadinSecurityAnnotation, details, "MEDIUM", type, List.of(), Map.of());
    }

    public SecurityAuthzDrift(String type, String severity, String location, String description,
                              String recommendation, String springSecurityExpression,
                              String vaadinSecurityAnnotation, Map<String, String> details,
                              String confidence, String ruleId, List<String> evidence) {
        this(type, severity, location, description, recommendation, springSecurityExpression,
                vaadinSecurityAnnotation, details, confidence, ruleId, evidence, Map.of());
    }

    @JsonProperty("schemaVersion")
    public String schemaVersion() { return "2.0"; }

    public enum DriftType {
        MISSING_VAADIN_SECURITY,
        MISSING_SPRING_SECURITY,
        ROLE_MISMATCH,
        SPEL_UNRESOLVABLE,
        ANONYMOUS_ALLOWED_MISMATCH,
        PERMIT_ALL_MISMATCH,
        SECURED_VS_ROLES_ALLOWED_MISMATCH,
        PRE_AUTHORIZE_WITHOUT_VAADIN_COUNTERPART,
        VAADIN_ROLES_WITHOUT_SPRING_COUNTERPART
    }

    public enum Severity {
        CRITICAL, HIGH, MEDIUM, LOW, INFO
    }
}