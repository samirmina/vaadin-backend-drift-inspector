package com.backendmcp.pipeline;

import java.util.List;
import java.util.Map;

/**
 * Result of pipeline/data structure analysis for a backend project.
 */
import com.fasterxml.jackson.annotation.JsonProperty;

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
) {
    @JsonProperty("schemaVersion")
    public String schemaVersion() { return "2.0"; }

    public String toSummary() {
        return "Pipeline Analysis (schema " + schemaVersion() + "): " + totalStages + " stages, " +
                totalDependencies + " dependencies, sequential=" + sequentialStages +
                ", parallelizable=" + parallelizableStages + ", criticalPath=" + criticalPathLength;
    }
}
