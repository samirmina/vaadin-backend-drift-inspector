package com.backendmcp.model;

import java.util.List;
import java.util.Map;

public record OpenApiSchema(
    String type,
    String format,
    String ref,
    String description,
    String title,
    List<String> required,
    Map<String, OpenApiSchema> properties,
    OpenApiSchema items,
    Map<String, String> enumValues,
    String example,
    String defaultValue,
    String discriminator,
    Map<String, OpenApiSchema> allOf,
    Map<String, OpenApiSchema> anyOf,
    Map<String, OpenApiSchema> oneOf,
    Map<String, String> xml,
    boolean nullable,
    boolean deprecated,
    boolean readOnly,
    boolean writeOnly
) {
    public OpenApiSchema(String type) {
        this(type, null, null, null, null, List.of(), Map.of(), null, Map.of(), null, null, null, Map.of(), Map.of(), Map.of(), Map.of(), false, false, false, false);
    }
    
    public OpenApiSchema(String ref, boolean isRef) {
        this(null, null, ref, null, null, List.of(), Map.of(), null, Map.of(), null, null, null, Map.of(), Map.of(), Map.of(), Map.of(), false, false, false, false);
    }
}