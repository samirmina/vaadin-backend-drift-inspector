package com.backendmcp.model;

public record BackendFeature(
    String name,
    String type,
    String className,
    String description
) {}
