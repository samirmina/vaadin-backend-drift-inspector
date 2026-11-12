package com.backendmcp.backend;

import java.util.List;
import java.util.Optional;

public record RepositoryMethod(
    String repositoryInterface,
    String methodName,
    String returnType,
    List<String> parameterTypes,
    List<String> parameterNames,
    QueryType queryType,
    String queryValue,
    boolean isModifying,
    boolean isNative,
    String lockMode,
    List<String> entityGraphAttributes,
    Optional<String> specificationType
) {
    public enum QueryType {
        DERIVED,
        ANNOTATED_QUERY,
        NAMED_QUERY,
        SPECIFICATION,
        QUERY_BY_EXAMPLE,
        ENTITY_GRAPH,
        PROJECTION,
        DELETE_QUERY,
        UNKNOWN
    }
}