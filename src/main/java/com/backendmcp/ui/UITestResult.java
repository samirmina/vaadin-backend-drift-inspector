package com.backendmcp.ui;

import com.fasterxml.jackson.annotation.JsonProperty;

public record UITestResult(
    String name,
    String description,
    boolean success,
    long durationMs,
    String errorMessage
) {
    @JsonProperty("schemaVersion")
    public String schemaVersion() { return "2.0"; }

    public static UITestResult passed(String name, String description, long durationMs) {
        return new UITestResult(name, description, true, durationMs, null);
    }

    public static UITestResult failed(String name, String description, long durationMs, String errorMessage) {
        return new UITestResult(name, description, false, durationMs, errorMessage);
    }

    public String toSummary() {
        return "UI Test (schema " + schemaVersion() + "): " + name + " " + (success ? "PASSED" : "FAILED") +
                " (" + durationMs + "ms)" + (errorMessage != null ? " - " + errorMessage : "");
    }
}