package com.backendmcp.pipeline;

import java.util.List;
import java.util.Map;

/**
 * Result of pipeline/data structure analysis for a backend project.
 */
public record PipelineAnalysisResult(
    List<PipelineStage> stages,
    List<DataDependency> dependencies,
    int totalStages,
    int totalDependencies,
    int sequentialStages,
    int parallelizableStages,
    int criticalPathLength,
    Map<String, List<String>> pipelineChains,
    Map<String, List<String>> dataFlowChains
) {}
