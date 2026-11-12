package com.backendmcp.dataflow;

import java.util.List;

public record TaintSink(
    String type,
    String name,
    String fullyQualifiedType,
    SinkKind kind,
    List<String> affectedFields,
    String repositoryMethod,
    String queryFragment
) {
    public enum SinkKind {
        REPOSITORY_QUERY_PARAMETER,
        REPOSITORY_QUERY_RETURN,
        SPEL_EXPRESSION,
        SQL_FRAGMENT,
        JPA_QUERY_METHOD,
        NATIVE_QUERY,
        ENTITY_GRAPH_ATTRIBUTE,
        TRANSACTIONAL_BOUNDARY
    }
}