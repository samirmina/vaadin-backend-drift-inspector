package com.backendmcp.model;

import java.util.List;
import java.util.Map;

public record OpenApiSecurityScheme(
    String type,
    String description,
    String name,
    String in,
    String scheme,
    String bearerFormat,
    String openIdConnectUrl,
    List<String> flows,
    Map<String, String> flowDetails
) {
    public OpenApiSecurityScheme(String type, String scheme) {
        this(type, null, null, null, scheme, null, null, List.of(), Map.of());
    }
}