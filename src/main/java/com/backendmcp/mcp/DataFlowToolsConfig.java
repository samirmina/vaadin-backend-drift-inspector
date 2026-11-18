package com.backendmcp.mcp;

import com.backendmcp.dataflow.DataFlowAnalyzer;
import com.backendmcp.dataflow.DataFlowReport;
import com.backendmcp.config.ConfigLoader;
import com.backendmcp.config.DriftInspectorConfig;
import com.backendmcp.platform.TargetProject;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Data flow analysis MCP tools.
 */
@Configuration
public class DataFlowToolsConfig {

    @Bean
    public ToolCallback analyzeDataflow() {
        return McpToolsConfig.tool("analyze_dataflow",
                "Analyze data flow from controllers through services to repositories. Detects N+1 queries, missing @Transactional, taint tracking, SpEL issues, and lazy loading risks. Supports multi-module Maven/Gradle projects.",
                McpToolsConfig.BACKEND_VAADIN_SCHEMA,
                args -> {
                    Path backendRoot = Paths.get((String) args.get("backendRoot"));
                    Path vaadinRoot = Paths.get((String) args.get("vaadinRoot"));
                    String configFile = (String) args.getOrDefault("configFile", "drift-inspector.yaml");
                    boolean multiModule = (Boolean) args.getOrDefault("multi_module", true);
                    
                    // Discover multi-module project for backend
                    Optional<TargetProject> backendProject = TargetProject.discover(backendRoot);
                    List<TargetProject> backendProjects;
                    if (backendProject.isPresent() && multiModule) {
                        backendProjects = backendProject.get().allProjects();
                    } else {
                        backendProjects = List.of(new TargetProject(backendRoot, null, backendRoot.getFileName().toString(), "unknown", List.of(), Map.of(), List.of()));
                    }
                    
                    // Discover multi-module project for vaadin
                    Optional<TargetProject> vaadinProject = TargetProject.discover(vaadinRoot);
                    List<TargetProject> vaadinProjects;
                    if (vaadinProject.isPresent() && multiModule) {
                        vaadinProjects = vaadinProject.get().allProjects();
                    } else {
                        vaadinProjects = List.of(new TargetProject(vaadinRoot, null, vaadinRoot.getFileName().toString(), "unknown", List.of(), Map.of(), List.of()));
                    }
                    
                    List<Map<String, Object>> allResults = new ArrayList<>();
                    
                    // Match backend and vaadin modules by name
                    for (TargetProject bp : backendProjects) {
                        String moduleName = bp.name();
                        Optional<TargetProject> matchingVaadin = vaadinProjects.stream()
                            .filter(v -> v.name().equals(moduleName))
                            .findFirst();
                        
                        Path vaadinPath = matchingVaadin.map(TargetProject::root).orElse(vaadinRoot);
                        DriftInspectorConfig config = ConfigLoader.load(Paths.get(configFile));
                        DataFlowAnalyzer analyzer = new DataFlowAnalyzer(bp.root(), vaadinPath);
                        DataFlowReport report = analyzer.analyze(bp.root(), vaadinPath);
                        
                        allResults.add(Map.of(
                            "module", moduleName,
                            "modulePath", bp.root().toString(),
                            "vaadinPath", vaadinPath.toString(),
                            "result", dataflowSummary(report)
                        ));
                    }
                    
                    return toJson(Map.of("modules", allResults));
                },
                McpToolsConfig::coverageGateFromArgs);
    }
    
    private String toJson(Object obj) {
        try {
            return new com.fasterxml.jackson.databind.ObjectMapper()
                    .writerWithDefaultPrettyPrinter().writeValueAsString(obj);
        } catch (Exception e) {
            return "{\"error\": \"" + e.getMessage() + "\"}";
        }
    }

    private static String dataflowSummary(DataFlowReport report) {
        StringBuilder sb = new StringBuilder();
        sb.append("=== Data Flow Analysis Report ===\n");
        sb.append("Total traces: ").append(report.getTotalTraces()).append("\n");
        sb.append("Total issues: ").append(report.getTotalIssues()).append("\n");
        sb.append("Critical: ").append(report.getCriticalCount()).append("\n");
        sb.append("High: ").append(report.getHighCount()).append("\n");
        sb.append("Medium: ").append(report.getMediumCount()).append("\n");
        sb.append("Low: ").append(report.getLowCount()).append("\n\n");
        report.getIssuesByType().forEach((t, c) -> sb.append("  ").append(t).append(": ").append(c).append("\n"));
        return sb.toString();
    }
}
