package com.backendmcp.model;

import java.util.List;
import java.util.Map;

public record OpenApiSpec(
    String openApiVersion,
    String infoTitle,
    String infoVersion,
    String basePath,
    List<OpenApiEndpoint> endpoints,
    Map<String, OpenApiSchema> schemas,
    Map<String, OpenApiSecurityScheme> securitySchemes,
    List<String> globalSecurityRequirements
) {
    public OpenApiSpec(String openApiVersion, String infoTitle, String infoVersion, String basePath) {
        this(openApiVersion, infoTitle, infoVersion, basePath, List.of(), Map.of(), Map.of(), List.of());
    }
}