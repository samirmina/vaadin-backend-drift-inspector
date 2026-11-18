package com.backendmcp.pipeline;

import java.util.List;

/**
 * Represents a single stage in a data processing pipeline.
 * A stage is a method or code block that transforms data from input to output.
 */
public record PipelineStage(
    String stageId,
    String stageName,
    String className,
    String methodName,
    String inputType,
    String outputType,
    String description,
    List<String> dependencies, // Stage IDs that must complete before this stage
    boolean parallelizable,    // True if this stage can run in parallel with siblings
    int estimatedComplexity    // 1-5 scale of complexity
) {}
