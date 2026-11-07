package com.backendmcp.model;

public record FrontendElement(
    String filePath,
    String elementType,
    String elementName,
    String referencedBackendEndpoint,
    String reason,
    Severity severity
) {
    public enum Severity { CRITICAL, HIGH, MEDIUM, LOW }
}
