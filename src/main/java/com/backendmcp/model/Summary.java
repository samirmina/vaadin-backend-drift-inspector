package com.backendmcp.model;

public record Summary(
    int totalOrphanedBindings,
    int totalMissingUiFeatures,
    int totalStructuralIssues,
    int totalVaadinPages,
    int pagesWithNavigation,
    int pagesWithProfessionalLayout,
    int pagesWithResponsiveLayout,
    int pagesWithTheming,
    int totalInteractiveElements,
    int totalNavigationComponents,
    String scanTimestamp
) {}
