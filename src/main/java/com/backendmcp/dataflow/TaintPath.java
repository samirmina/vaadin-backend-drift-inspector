package com.backendmcp.dataflow;

import java.util.List;

public record TaintPath(
    TaintSource source,
    TaintSink sink,
    List<TaintStep> steps,
    boolean isComplete,
    String riskLevel,
    String description
) {
    public record TaintStep(
        String fromComponent,
        String toComponent,
        String methodName,
        String parameterName,
        String dataTransformation,
        boolean isSanitized
    ) {}
}