package com.backendmcp.security;

import java.util.List;
import java.util.Map;

public record SecurityAuthzDrift(
    String type,
    String severity,
    String location,
    String description,
    String recommendation,
    String springSecurityExpression,
    String vaadinSecurityAnnotation,
    Map<String, String> details
) {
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