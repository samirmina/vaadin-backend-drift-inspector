package com.backendmcp.model;

import java.util.Map;

public record OpenApiResponse(
    String description,
    String contentType,
    String schemaType,
    String schemaFormat,
    String schemaRef,
    Map<String, String> headers,
    Map<String, String> examples
) {
    public OpenApiResponse(String description, String contentType, String schemaType) {
        this(description, contentType, schemaType, null, null, Map.of(), Map.of());
    }
    
    public OpenApiResponse(String description, String contentType, String schemaRef, boolean isRef) {
        this(description, contentType, null, null, schemaRef, Map.of(), Map.of());
    }
}