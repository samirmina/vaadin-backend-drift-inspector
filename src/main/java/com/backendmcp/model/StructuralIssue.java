package com.backendmcp.model;

public record StructuralIssue(
    String location,
    String issueType,
    String description,
    String suggestion,
    Severity severity
) {
    public enum Severity { CRITICAL, HIGH, MEDIUM, LOW }
}
