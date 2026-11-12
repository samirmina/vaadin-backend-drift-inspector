package com.backendmcp.dataflow;

import java.util.List;
import java.util.Optional;

public record TransactionalBoundary(
    String componentClass,
    String methodName,
    boolean hasTransactional,
    PropagationType propagation,
    IsolationLevel isolation,
    boolean readOnly,
    int timeout,
    List<String> rollbackFor,
    List<String> noRollbackFor,
    String boundaryType,
    List<String> calledTransactionalMethods,
    boolean isBoundaryStart,
    boolean isBoundaryEnd
) {
    public enum PropagationType {
        REQUIRED,
        SUPPORTS,
        MANDATORY,
        REQUIRES_NEW,
        NOT_SUPPORTED,
        NEVER,
        NESTED,
        UNKNOWN
    }

    public enum IsolationLevel {
        DEFAULT,
        READ_UNCOMMITTED,
        READ_COMMITTED,
        REPEATABLE_READ,
        SERIALIZABLE,
        UNKNOWN
    }

    public enum BoundaryType {
        CONTROLLER_METHOD,
        SERVICE_METHOD,
        REPOSITORY_METHOD,
        EVENT_LISTENER,
        SCHEDULED_METHOD,
        ASYNC_METHOD,
        TRANSACTION_TEMPLATE,
        PROGRAMMATIC,
        UNKNOWN
    }

    public static TransactionalBoundary nonTransactional(String componentClass, String methodName, BoundaryType type) {
        return new TransactionalBoundary(
            componentClass, methodName, false,
            PropagationType.UNKNOWN, IsolationLevel.UNKNOWN, false, -1,
            List.of(), List.of(), type.name(), List.of(), false, false
        );
    }
}