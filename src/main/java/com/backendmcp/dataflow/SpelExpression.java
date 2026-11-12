package com.backendmcp.dataflow;

import java.util.List;
import java.util.Map;

public record SpelExpression(
    String rawExpression,
    String annotationType,
    String location,
    SpelType type,
    List<SpelReference> references,
    Map<String, String> resolvedValues,
    boolean isResolvable,
    String resolutionError
) {
    public enum SpelType {
        QUERY_PARAMETER,
        QUERY_PROJECTION,
        SECURITY_EXPRESSION,
        VALUE_INJECTION,
        CONDITIONAL_EXPRESSION,
        ENTITY_GRAPH_ATTRIBUTE,
        UNKNOWN
    }

    public record SpelReference(
        String reference,
        ReferenceKind kind,
        String resolvedType,
        boolean isResolvable
    ) {
        public enum ReferenceKind {
            BEAN_REFERENCE,
            TYPE_REFERENCE,
            ROOT_OBJECT,
            METHOD_PARAMETER,
            THIS_REFERENCE,
            TARGET_REFERENCE,
            UNKNOWN
        }
    }
}