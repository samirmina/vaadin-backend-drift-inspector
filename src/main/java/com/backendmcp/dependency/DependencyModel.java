package com.backendmcp.dependency;

import java.util.List;
import java.util.Map;

/**
 * Result of dependency analysis for a backend project.
 */
public record DependencyModel(
    List<DependencyNode> nodes,
    List<DependencyEdge> edges,
    int totalClasses,
    int totalDependencies,
    int circularDependencies,
    int orphanedClasses,
    Map<String, List<String>> cycles
) {}
