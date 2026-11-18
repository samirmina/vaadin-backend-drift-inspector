package com.backendmcp.pipeline;

import java.util.List;

/**
 * Represents a data dependency between two pipeline stages or variables.
 */
public record DataDependency(
    String sourceVariable,
    String targetVariable,
    String sourceClass,
    String targetClass,
    String sourceMethod,
    String targetMethod,
    String dependencyType, // "assignment", "method_call", "field_access", "return_value", "parameter"
    int lineNumber
) {}
