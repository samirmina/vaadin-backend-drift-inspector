package com.backendmcp.model;

public record MissingUiFeature(
    String backendComponent,
    String featureType,
    String description,
    String suggestedVaadinComponent,
    Priority priority
) {
    public enum Priority { IMMEDIATE, HIGH, MEDIUM, LOW }
}
