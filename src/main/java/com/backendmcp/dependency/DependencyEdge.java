package com.backendmcp.dependency;

import java.util.List;

/**
 * Represents a dependency edge between two classes in the dependency graph.
 */
public record DependencyEdge(
    String sourceClass,
    String targetClass,
    String sourceMethod,
    String targetMethod,
    String dependencyType, // "method_call", "field_access", "type_reference", "inheritance", "injection"
    int callCount
) {}
