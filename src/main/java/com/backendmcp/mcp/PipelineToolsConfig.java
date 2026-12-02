package com.backendmcp.mcp;

import com.backendmcp.dependency.DependencyAnalyzer;
import com.backendmcp.dependency.DependencyEdge;
import com.backendmcp.dependency.DependencyModel;
import com.backendmcp.dependency.DependencyNode;
import com.backendmcp.pipeline.DataDependency;
import com.backendmcp.pipeline.PipelineAnalyzer;
import com.backendmcp.pipeline.PipelineAnalysisResult;
import com.backendmcp.pipeline.PipelineStage;
import com.backendmcp.platform.TargetProject;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Pipeline and dependency analysis MCP tools.
 */
@Configuration
public class PipelineToolsConfig {

    @Bean
    public ToolCallback analyzePipeline() {
        return McpToolsConfig.tool("analyze_pipeline",
                "Analyze pipeline and data structure patterns in a Spring Boot backend project. Detects pipeline stages, data dependencies, sequential vs parallelizable stages, critical path length, and data flow chains from controller to repository. Supports multi-module Maven/Gradle projects.",
                McpToolsConfig.BACKEND_ONLY_SCHEMA,
                args -> {
                    Path backendRoot = Paths.get((String) args.get("backendRoot"));
                    boolean multiModule = (Boolean) args.getOrDefault("multi_module", true);
                    
                    // Discover multi-module project
                    Optional<TargetProject> targetProject = TargetProject.discover(backendRoot);
                    List<TargetProject> projectsToAnalyze;
                    if (targetProject.isPresent() && multiModule) {
                        projectsToAnalyze = targetProject.get().allProjects();
                    } else {
                        projectsToAnalyze = List.of(new TargetProject(backendRoot, null, backendRoot.getFileName().toString(), "unknown", List.of(), Map.of(), List.of()));
                    }
                    
                    List<Map<String, Object>> allResults = new ArrayList<>();
                    
                    for (TargetProject project : projectsToAnalyze) {
                        Path modulePath = project.root();
                        com.backendmcp.config.DriftInspectorConfig config; try { config = com.backendmcp.config.ConfigLoader.load(java.nio.file.Paths.get((String) args.getOrDefault("configFile","drift-inspector.yaml"))); } catch (Exception e) { config = new com.backendmcp.config.DriftInspectorConfig(); } PipelineAnalysisResult result = new PipelineAnalyzer(modulePath).analyze(modulePath, config);
                        allResults.add(Map.of(
                            "module", project.name(),
                            "modulePath", modulePath.toString(),
                            "result", pipelineSummary(result)
                        ));
                    }
                    
                    return toJson(Map.of("modules", allResults));
                },
                McpToolsConfig::coverageGateFromArgs);
    }

    @Bean
    public ToolCallback analyzeDependencies() {
        return McpToolsConfig.tool("analyze_dependencies",
                "Analyze dependency graph of a Spring Boot backend project. Detects class-to-class dependencies (method calls, field access, type references, inheritance, injection), circular dependencies, and orphaned classes. Supports multi-module Maven/Gradle projects.",
                McpToolsConfig.BACKEND_ONLY_SCHEMA,
                args -> {
                    Path backendRoot = Paths.get((String) args.get("backendRoot"));
                    boolean multiModule = (Boolean) args.getOrDefault("multi_module", true);
                    
                    // Discover multi-module project
                    Optional<TargetProject> targetProject = TargetProject.discover(backendRoot);
                    List<TargetProject> projectsToAnalyze;
                    if (targetProject.isPresent() && multiModule) {
                        projectsToAnalyze = targetProject.get().allProjects();
                    } else {
                        projectsToAnalyze = List.of(new TargetProject(backendRoot, null, backendRoot.getFileName().toString(), "unknown", List.of(), Map.of(), List.of()));
                    }
                    
                    List<Map<String, Object>> allResults = new ArrayList<>();
                    
                    for (TargetProject project : projectsToAnalyze) {
                        Path modulePath = project.root();
                        com.backendmcp.config.DriftInspectorConfig config;
                        try { config = com.backendmcp.config.ConfigLoader.load(java.nio.file.Paths.get((String) args.getOrDefault("configFile","drift-inspector.yaml"))); } catch (Exception e) { config = new com.backendmcp.config.DriftInspectorConfig(); }
                        DependencyModel model = new DependencyAnalyzer(modulePath).analyze(modulePath, config);
                        allResults.add(Map.of(
                            "module", project.name(),
                            "modulePath", modulePath.toString(),
                            "result", dependencySummary(model)
                        ));
                    }
                    
                    return toJson(Map.of("modules", allResults));
                },
                McpToolsConfig::coverageGateFromArgs);
    }
    
    private String toJson(Object obj) { return McpToolsConfig.serialize(obj); }

    private static String dependencySummary(DependencyModel model) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== Dependency Analysis Report ===\n");
        sb.append("Total Classes: ").append(model.totalClasses()).append("\n");
        sb.append("Total Dependencies: ").append(model.totalDependencies()).append("\n");
        sb.append("Circular Dependencies: ").append(model.circularDependencies()).append("\n");
        sb.append("Orphaned Classes: ").append(model.orphanedClasses()).append("\n");
        sb.append("\nNodes:\n");
        model.nodes().stream()
            .sorted(Comparator.comparing(DependencyNode::className))
            .forEach(n -> sb.append("  ").append(n.type()).append(": ").append(n.className())
                .append(" (").append(n.methodCount()).append(" methods, ")
                .append(n.fieldCount()).append(" fields)\n"));
        sb.append("\nDependencies:\n");
        model.edges().stream()
            .sorted(Comparator.comparing(DependencyEdge::sourceClass))
            .forEach(e -> sb.append("  ").append(e.sourceClass()).append(" -> ")
                .append(e.targetClass()).append(" (").append(e.dependencyType()).append(")\n"));
        if (!model.cycles().isEmpty()) {
            sb.append("\nCycles:\n");
            model.cycles().forEach((start, cycle) ->
                sb.append("  ").append(start).append(" -> ").append(String.join(" -> ", cycle)).append("\n"));
        }
        sb.append("\nData Flow Chains:\n");
        return sb.toString();
    }

    private static String pipelineSummary(PipelineAnalysisResult result) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== Pipeline Analysis Report ===\n");
        sb.append("Total Stages: ").append(result.totalStages()).append("\n");
        sb.append("Total Dependencies: ").append(result.totalDependencies()).append("\n");
        sb.append("Sequential Stages: ").append(result.sequentialStages()).append("\n");
        sb.append("Parallelizable Stages: ").append(result.parallelizableStages()).append("\n");
        sb.append("Critical Path Length: ").append(result.criticalPathLength()).append("\n");
        sb.append("\nPipeline Stages:\n");
        result.stages().stream()
            .sorted(Comparator.comparing(PipelineStage::stageId))
            .forEach(s -> sb.append("  ")
                .append(s.stageId()).append(": ").append(s.stageName())
                .append(" [").append(s.className()).append("#").append(s.methodName()).append("]")
                .append(" input=").append(s.inputType()).append(", output=").append(s.outputType())
                .append(", parallelizable=").append(s.parallelizable())
                .append(", complexity=").append(s.estimatedComplexity()).append("\n"));
        sb.append("\nData Dependencies:\n");
        result.dependencies().stream()
            .sorted(Comparator.comparing(DataDependency::sourceVariable))
            .forEach(d -> sb.append("  ")
                .append(d.sourceVariable()).append(" -> ").append(d.targetVariable())
                .append(" [").append(d.sourceClass()).append("#").append(d.sourceMethod()).append("]")
                .append(" -> [").append(d.targetClass()).append("#").append(d.targetMethod()).append("]")
                .append(" (").append(d.dependencyType()).append(")\n"));
        if (!result.pipelineChains().isEmpty()) {
            sb.append("\nPipeline Chains:\n");
            result.pipelineChains().forEach((stageId, deps) ->
                sb.append("  ").append(stageId).append(" -> ")
                    .append(String.join(" -> ", deps)).append("\n"));
        }
        if (!result.dataFlowChains().isEmpty()) {
            sb.append("\nData Flow Chains:\n");
            result.dataFlowChains().forEach((sourceVar, targets) ->
                sb.append("  ").append(sourceVar).append(" -> ")
                    .append(String.join(" -> ", targets)).append("\n"));
        }
        return sb.toString();
    }
}
