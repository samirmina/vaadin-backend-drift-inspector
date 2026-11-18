package com.backendmcp.dependency;

import java.util.List;

/**
 * Represents a node (class) in the dependency graph.
 */
public record DependencyNode(
    String className,
    String packageName,
    String type, // "controller", "service", "repository", "entity", "dto", "component", "other"
    List<String> annotations,
    List<String> extendedTypes,
    List<String> implementedInterfaces,
    int methodCount,
    int fieldCount
) {}
