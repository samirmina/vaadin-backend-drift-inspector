package com.backendmcp.model;

import java.util.List;

public record BackendFeature(
    String endpoint,
    String method,
    String description,
    List<String> parameters,
    String businessLogicReference,
    Priority priority
) {
    public enum Priority { IMMEDIATE, HIGH, MEDIUM, LOW }
}
