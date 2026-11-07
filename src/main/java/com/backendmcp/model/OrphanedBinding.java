package com.backendmcp.model;

public record OrphanedBinding(
    String vaadinView,
    String bindingType,
    String referencedBackendElement,
    String reason,
    Severity severity
) {
    public enum Severity { CRITICAL, HIGH, MEDIUM, LOW }
}
