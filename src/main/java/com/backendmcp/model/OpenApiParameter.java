package com.backendmcp.model;

import java.util.Map;

public record OpenApiParameter(
    String name,
    String in,
    String description,
    boolean required,
    boolean deprecated,
    boolean allowEmptyValue,
    String schemaType,
    String schemaFormat,
    String schemaRef,
    String example,
    Map<String, String> schemaProperties
) {
    public OpenApiParameter(String name, String in, boolean required, String schemaType) {
        this(name, in, null, required, false, false, schemaType, null, null, null, Map.of());
    }
    
    public OpenApiParameter(String name, String in, boolean required, String schemaRef, boolean isRef) {
        this(name, in, null, required, false, false, null, null, schemaRef, null, Map.of());
    }
}