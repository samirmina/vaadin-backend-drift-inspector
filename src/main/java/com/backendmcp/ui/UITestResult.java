package com.backendmcp.ui;

public record UITestResult(
    String name,
    String description,
    boolean success,
    long durationMs,
    String errorMessage
) {
    public static UITestResult passed(String name, String description, long durationMs) {
        return new UITestResult(name, description, true, durationMs, null);
    }

    public static UITestResult failed(String name, String description, long durationMs, String errorMessage) {
        return new UITestResult(name, description, false, durationMs, errorMessage);
    }
}