package com.backendmcp.dataflow;

import java.util.List;
import java.util.Optional;

public record RepositoryQuery(
    String repositoryInterface,
    String methodName,
    QueryOrigin origin,
    String rawQuery,
    String derivedQuery,
    List<String> parameters,
    List<String> returnTypes,
    List<SpelExpression> spelExpressions,
    boolean hasEntityGraph,
    List<String> entityGraphAttributes,
    boolean isModifying,
    boolean isNative,
    String lockMode,
    QueryComplexity complexity
) {
    public enum QueryOrigin {
        DERIVED_METHOD_NAME,
        ANNOTATED_QUERY,
        NAMED_QUERY,
        SPECIFICATION,
        QUERY_BY_EXAMPLE,
        ENTITY_GRAPH,
        PROJECTION,
        UNKNOWN
    }

    public enum QueryComplexity {
        SIMPLE,
        MODERATE,
        COMPLEX,
        POTENTIALLY_N_PLUS_ONE
    }

    public Optional<String> getEffectiveQuery() {
        return Optional.ofNullable(rawQuery != null && !rawQuery.isBlank() ? rawQuery : derivedQuery);
    }
}