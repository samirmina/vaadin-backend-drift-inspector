package com.backendmcp.model;

import java.util.List;
import java.util.Map;

public record OpenApiEndpoint(
    String path,
    String httpMethod,
    String operationId,
    String summary,
    String description,
    List<OpenApiParameter> parameters,
    OpenApiResponse successResponse,
    Map<Integer, OpenApiResponse> errorResponses,
    List<String> securityRequirements,
    List<String> tags,
    boolean deprecated
) {
    public OpenApiEndpoint(String path, String httpMethod, String operationId) {
        this(path, httpMethod, operationId, null, null, List.of(), null, Map.of(), List.of(), List.of(), false);
    }
}