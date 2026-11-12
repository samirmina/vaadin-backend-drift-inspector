package com.backendmcp.dataflow;

import java.util.List;

public record TaintSource(
    String type,
    String name,
    String fullyQualifiedType,
    List<String> taintedFields,
    TaintOrigin origin
) {
    public enum TaintOrigin {
        CONTROLLER_PARAMETER,
        CONTROLLER_PATH_VARIABLE,
        CONTROLLER_REQUEST_BODY,
        CONTROLLER_REQUEST_PARAM,
        SERVICE_METHOD_PARAMETER,
        REPOSITORY_METHOD_PARAMETER,
        SPEL_EXPRESSION,
        EXTERNAL_INPUT
    }
}