package com.backendmcp.performance;

import java.util.List;

/**
 * Represents a single performance issue detected in a backend project.
 */
public record PerformanceIssue(
    String issueType,
    String severity,
    String className,
    String methodName,
    String description,
    String suggestion,
    int lineNumber
) {}
